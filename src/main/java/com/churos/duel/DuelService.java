package com.churos.duel;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coeur du systeme de duels : demandes, arene, compte a rebours, mort,
 * abandon et restauration. Aucun inventaire n'est vide au demarrage : seuls
 * des instantanes sont conserves pour restaurer les joueurs apres la mort.
 * Le service ne travaille que sur le thread principal.
 */
final class DuelService {

    private static final Set<String> BLOCKED_COMMANDS = Set.of(
            "spawn", "sethome", "home", "homes", "delhome", "tpa", "tpaccept", "tpdeny",
            "rtp", "rtpqueue", "rtpqueu", "rtpq", "shop", "boutique", "sell",
            "ah", "hdv", "orders", "commande", "kit", "kits", "warp", "warps");

    private final ChurosSMP plugin;
    private final Map<UUID, DuelRequest> requests = new ConcurrentHashMap<>();
    private final Map<UUID, Duel> duels = new ConcurrentHashMap<>();
    private final Map<UUID, Snapshot> pendingRespawn = new ConcurrentHashMap<>();

    DuelService(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------- demandes

    void request(Player challenger, String targetName, long wager) {
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            plugin.msg().send(challenger, "general.target-offline");
            return;
        }
        if (target.equals(challenger)) {
            plugin.msg().send(challenger, "duel.self");
            return;
        }
        if (duels.containsKey(challenger.getUniqueId())) {
            plugin.msg().send(challenger, "duel.in-duel");
            return;
        }
        if (duels.containsKey(target.getUniqueId())) {
            plugin.msg().send(challenger, "duel.busy");
            return;
        }
        long stake = Math.max(0L, wager);
        if (stake > 0 && !plugin.economy().has(challenger.getUniqueId(), stake)) {
            plugin.msg().send(challenger, "duel.wager-insufficient", "amount", Text.money(stake));
            Fx.error(challenger);
            return;
        }
        int seconds = Math.max(10, plugin.cfg().main().integer("duel.request-seconds", 60));
        DuelRequest previous = requests.put(target.getUniqueId(),
                new DuelRequest(challenger.getUniqueId(), challenger.getName(),
                        System.currentTimeMillis() + seconds * 1000L, stake));
        if (previous != null) {
            Player old = Bukkit.getPlayer(previous.challenger());
            if (old != null) {
                plugin.msg().send(old, "duel.expired");
            }
        }
        if (stake > 0) {
            plugin.msg().send(challenger, "duel.sent-wager", "player", target.getName(),
                    "time", Text.duration(seconds * 1000L), "amount", Text.money(stake));
            plugin.msg().send(target, "duel.received-wager", "player", challenger.getName(),
                    "amount", Text.money(stake));
        } else {
            plugin.msg().send(challenger, "duel.sent",
                    "player", target.getName(), "time", Text.duration(seconds * 1000L));
            plugin.msg().send(target, "duel.received", "player", challenger.getName());
        }
        Fx.click(challenger);
        Fx.click(target);
    }

    void accept(Player target, String expectedName) {
        if (duels.containsKey(target.getUniqueId())) {
            plugin.msg().send(target, "duel.in-duel");
            return;
        }
        DuelRequest request = requests.get(target.getUniqueId());
        if (request != null && request.expired(System.currentTimeMillis())) {
            requests.remove(target.getUniqueId());
            plugin.msg().send(target, "duel.expired");
            return;
        }
        if (request == null || (expectedName != null && !request.name().equalsIgnoreCase(expectedName))) {
            plugin.msg().send(target, "duel.no-request",
                    "player", expectedName == null ? "inconnu" : expectedName);
            return;
        }
        Player challenger = Bukkit.getPlayer(request.challenger());
        if (challenger == null || !challenger.isOnline()) {
            plugin.msg().send(target, "general.target-offline");
            return;
        }
        if (duels.containsKey(challenger.getUniqueId())) {
            plugin.msg().send(target, "duel.busy");
            return;
        }
        Arena arena = arena();
        if (arena == null) {
            plugin.msg().send(challenger, "duel.no-arena");
            plugin.msg().send(target, "duel.no-arena");
            Fx.error(target);
            return;
        }
        long wager = request.wager();
        if (wager > 0) {
            if (!plugin.economy().has(challenger.getUniqueId(), wager)
                    || !plugin.economy().has(target.getUniqueId(), wager)) {
                plugin.msg().send(challenger, "duel.wager-insufficient", "amount", Text.money(wager));
                plugin.msg().send(target, "duel.wager-insufficient", "amount", Text.money(wager));
                Fx.error(target);
                return;
            }
            if (!plugin.economy().withdraw(challenger.getUniqueId(), wager)) {
                plugin.msg().send(challenger, "duel.wager-insufficient", "amount", Text.money(wager));
                plugin.msg().send(target, "duel.wager-insufficient", "amount", Text.money(wager));
                return;
            }
            if (!plugin.economy().withdraw(target.getUniqueId(), wager)) {
                plugin.economy().refund(challenger.getUniqueId(), wager);
                plugin.msg().send(challenger, "duel.wager-insufficient", "amount", Text.money(wager));
                plugin.msg().send(target, "duel.wager-insufficient", "amount", Text.money(wager));
                Fx.error(target);
                return;
            }
            plugin.economy().log(challenger.getUniqueId(), "DUEL", -wager, "Mise de duel");
            plugin.economy().log(target.getUniqueId(), "DUEL", -wager, "Mise de duel");
        }
        // La demande n'est consommee qu'une fois tous les controles passes.
        requests.remove(target.getUniqueId());
        start(challenger, target, arena, wager);
    }

    void deny(Player target, String expectedName) {
        DuelRequest request = requests.get(target.getUniqueId());
        if (request == null || (expectedName != null && !request.name().equalsIgnoreCase(expectedName))) {
            plugin.msg().send(target, "duel.no-request",
                    "player", expectedName == null ? "inconnu" : expectedName);
            return;
        }
        requests.remove(target.getUniqueId());
        Player challenger = Bukkit.getPlayer(request.challenger());
        if (challenger != null) {
            plugin.msg().send(challenger, "duel.denied", "player", target.getName());
            Fx.error(challenger);
        }
        plugin.msg().sendRaw(target, plugin.msg().prefix() + "&7Demande de duel refusee.");
    }

    void leave(Player player) {
        Duel duel = duels.get(player.getUniqueId());
        if (duel == null) {
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&7Tu n'es pas en duel.");
            return;
        }
        finishForfeit(duel, player);
    }

    // --------------------------------------------------------------- arene

    void setArena(Player player, String point) {
        Location location = player.getLocation();
        String base = "duel.arena.p" + point;
        var conf = plugin.cfg().main();
        conf.raw().set("duel.arena.world", location.getWorld().getName());
        conf.raw().set(base + ".x", location.getX());
        conf.raw().set(base + ".y", location.getY());
        conf.raw().set(base + ".z", location.getZ());
        conf.raw().set(base + ".yaw", (double) location.getYaw());
        conf.raw().set(base + ".pitch", (double) location.getPitch());
        conf.save();
        plugin.msg().send(player, "duel.arena-set", "point", point);
        Fx.success(player);
    }

    private Arena arena() {
        var conf = plugin.cfg().main();
        String worldName = conf.str("duel.arena.world", "");
        if (worldName.isBlank()) {
            return null;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null || !conf.has("duel.arena.p1.x") || !conf.has("duel.arena.p2.x")) {
            return null;
        }
        Location first = location(conf, world, "duel.arena.p1");
        Location second = location(conf, world, "duel.arena.p2");
        return first == null || second == null ? null : new Arena(first, second);
    }

    private Location location(com.churos.core.Conf conf, World world, String base) {
        if (!conf.has(base + ".x") || !conf.has(base + ".y") || !conf.has(base + ".z")) {
            return null;
        }
        return new Location(world,
                conf.dec(base + ".x", 0D),
                conf.dec(base + ".y", 64D),
                conf.dec(base + ".z", 0D),
                (float) conf.dec(base + ".yaw", 0D),
                (float) conf.dec(base + ".pitch", 0D));
    }

    // --------------------------------------------------------- demarrage

    private void start(Player first, Player second, Arena arena, long wager) {
        Snapshot firstSaved = snapshot(first);
        Snapshot secondSaved = snapshot(second);
        Duel duel = new Duel(first.getUniqueId(), first.getName(), firstSaved,
                second.getUniqueId(), second.getName(), secondSaved, wager);
        duels.put(first.getUniqueId(), duel);
        duels.put(second.getUniqueId(), duel);
        plugin.msg().send(first, "duel.accepted", "player", second.getName());
        plugin.msg().send(second, "duel.accepted", "player", first.getName());
        prepare(first, arena.first());
        prepare(second, arena.second());
        countdown(duel);
    }

    private void prepare(Player player, Location location) {
        player.setFallDistance(0F);
        player.setFireTicks(0);
        player.setFoodLevel(20);
        player.setSaturation(5F);
        player.setHealth(maxHealth(player));
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
        Fx.title(player, "&e&lDUEL", "&7Preparation...", 0, 30, 5);
    }

    private void countdown(Duel duel) {
        int seconds = Math.max(1, plugin.cfg().main().integer("duel.countdown-seconds", 3));
        BukkitTask task = plugin.getServer().getScheduler().runTaskTimer(plugin, new Runnable() {
            private int left = seconds;

            @Override
            public void run() {
                Player first = Bukkit.getPlayer(duel.first());
                Player second = Bukkit.getPlayer(duel.second());
                if (first == null || second == null
                        || duels.get(duel.first()) != duel || duels.get(duel.second()) != duel) {
                    duel.cancelCountdown();
                    abort(duel);
                    return;
                }
                if (left <= 0) {
                    duel.active(true);
                    plugin.msg().send(first, "duel.start");
                    plugin.msg().send(second, "duel.start");
                    Fx.title(first, "&a&lCOMBAT !", "&7vs &f" + second.getName(), 0, 20, 5);
                    Fx.title(second, "&a&lCOMBAT !", "&7vs &f" + first.getName(), 0, 20, 5);
                    Fx.success(first);
                    Fx.success(second);
                    duel.cancelCountdown();
                    return;
                }
                plugin.msg().send(first, "duel.countdown",
                        "player", second.getName(), "time", left + "s");
                plugin.msg().send(second, "duel.countdown",
                        "player", first.getName(), "time", left + "s");
                Fx.title(first, "&e&l" + left, "&7vs &f" + second.getName(), 0, 20, 0);
                Fx.title(second, "&e&l" + left, "&7vs &f" + first.getName(), 0, 20, 0);
                left--;
            }
        }, 0L, 20L);
        duel.countdown(task);
    }

    // -------------------------------------------------------------- fin

    void onDeath(PlayerDeathEvent event, Player dead) {
        Duel duel = duels.get(dead.getUniqueId());
        if (duel == null) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        pendingRespawn.put(dead.getUniqueId(), duel.saved(dead.getUniqueId()));

        if (!duel.active()) {
            removeDuel(duel);
            refundWagers(duel);
            Player other = Bukkit.getPlayer(duel.other(dead.getUniqueId()));
            if (other != null && other.isOnline()) {
                plugin.msg().send(other, "duel.draw");
                applySnapshotLater(other, duel.saved(other.getUniqueId()), 1L);
            }
            plugin.msg().send(dead, "duel.draw");
            return;
        }

        UUID otherId = duel.other(dead.getUniqueId());
        Player other = Bukkit.getPlayer(otherId);
        removeDuel(duel);
        plugin.msg().send(dead, "duel.lose", "player", duel.name(otherId));
        loseWager(duel, dead);
        Fx.error(dead);
        if (other != null && other.isOnline()) {
            plugin.msg().send(other, "duel.win", "player", dead.getName());
            Fx.success(other);
            applySnapshotLater(other, duel.saved(otherId), 1L);
        }
        payoutWinner(duel, otherId);
    }

    void onRespawn(PlayerRespawnEvent event, Player player) {
        Snapshot saved = pendingRespawn.remove(player.getUniqueId());
        if (saved == null) {
            return;
        }
        if (saved.location() != null && saved.location().getWorld() != null) {
            event.setRespawnLocation(saved.location());
        }
        plugin.later(() -> {
            if (player.isOnline()) {
                applySnapshot(player, saved, true);
            }
        }, 1L);
    }

    void onQuit(Player player) {
        UUID uuid = player.getUniqueId();
        requests.remove(uuid);
        requests.values().removeIf(request -> request.challenger().equals(uuid));
        pendingRespawn.remove(uuid);
        Duel duel = duels.get(uuid);
        if (duel == null) {
            return;
        }
        UUID otherId = duel.other(uuid);
        Player other = Bukkit.getPlayer(otherId);
        removeDuel(duel);
        if (other != null && other.isOnline()) {
            plugin.msg().send(other, "duel.forfeit", "player", player.getName());
            plugin.msg().send(other, "duel.win", "player", player.getName());
            Fx.success(other);
            applySnapshotLater(other, duel.saved(otherId), 1L);
        }
        if (duel.active()) {
            payoutWinner(duel, otherId);
            loseWager(duel, player);
        } else {
            refundWagers(duel);
        }
    }

    private void finishForfeit(Duel duel, Player leaver) {
        UUID otherId = duel.other(leaver.getUniqueId());
        Player other = Bukkit.getPlayer(otherId);
        removeDuel(duel);
        plugin.msg().send(leaver, "duel.left");
        applySnapshotLater(leaver, duel.saved(leaver.getUniqueId()), 1L);
        Fx.error(leaver);
        if (other != null && other.isOnline()) {
            plugin.msg().send(other, "duel.forfeit", "player", leaver.getName());
            plugin.msg().send(other, "duel.win", "player", leaver.getName());
            Fx.success(other);
            applySnapshotLater(other, duel.saved(otherId), 1L);
        }
        payoutWinner(duel, otherId);
        loseWager(duel, leaver);
    }

    private void payoutWinner(Duel duel, UUID winnerId) {
        long wager = duel.wager();
        if (wager <= 0) {
            return;
        }
        long pot = wager * 2L;
        plugin.economy().refund(winnerId, pot);
        plugin.economy().log(winnerId, "DUEL", pot, "Gain de duel");
        Player winner = Bukkit.getPlayer(winnerId);
        if (winner != null) {
            plugin.msg().send(winner, "duel.wager-won", "amount", Text.money(pot));
            Fx.money(winner);
        }
    }

    private void loseWager(Duel duel, Player loser) {
        if (duel.wager() <= 0 || loser == null) {
            return;
        }
        plugin.msg().send(loser, "duel.wager-lost", "amount", Text.money(duel.wager()));
    }

    private void refundWagers(Duel duel) {
        long wager = duel.wager();
        if (wager <= 0) {
            return;
        }
        for (UUID id : List.of(duel.first(), duel.second())) {
            plugin.economy().refund(id, wager);
            plugin.economy().log(id, "DUEL", wager, "Remboursement de mise");
            Player online = Bukkit.getPlayer(id);
            if (online != null) {
                plugin.msg().send(online, "duel.wager-refunded", "amount", Text.money(wager));
            }
        }
    }

    private void abort(Duel duel) {
        if (duels.get(duel.first()) != duel) {
            return;
        }
        removeDuel(duel);
        refundWagers(duel);
        Player first = Bukkit.getPlayer(duel.first());
        Player second = Bukkit.getPlayer(duel.second());
        if (first != null && first.isOnline()) {
            plugin.msg().send(first, "duel.draw");
            applySnapshotLater(first, duel.saved(duel.first()), 1L);
        }
        if (second != null && second.isOnline()) {
            plugin.msg().send(second, "duel.draw");
            applySnapshotLater(second, duel.saved(duel.second()), 1L);
        }
    }

    private void removeDuel(Duel duel) {
        if (duels.get(duel.first()) != duel) {
            return;
        }
        duels.remove(duel.first());
        duels.remove(duel.second());
        duel.cancelCountdown();
    }

    // ------------------------------------------------------------ events

    void onCommand(PlayerCommandPreprocessEvent event) {
        if (!plugin.cfg().main().bool("duel.block-commands", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (!duels.containsKey(player.getUniqueId())) {
            return;
        }
        String message = event.getMessage().trim().toLowerCase(Locale.ROOT);
        if (!message.startsWith("/")) {
            return;
        }
        String label = message.substring(1).split("\\s+", 2)[0];
        int namespace = label.indexOf(':');
        if (namespace >= 0) {
            label = label.substring(namespace + 1);
        }
        if (BLOCKED_COMMANDS.contains(label)) {
            event.setCancelled(true);
            plugin.msg().send(player, "duel.no-commands");
        }
    }

    void onTeleport(PlayerTeleportEvent event) {
        if (duels.containsKey(event.getPlayer().getUniqueId())
                && event.getCause() != PlayerTeleportEvent.TeleportCause.PLUGIN) {
            event.setCancelled(true);
        }
    }

    void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Duel duel = duels.get(victim.getUniqueId());
        if (duel == null) {
            return;
        }
        if (!duel.active()) {
            event.setCancelled(true);
            return;
        }
        Player attacker = null;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        if (attacker != null) {
            Duel attackerDuel = duels.get(attacker.getUniqueId());
            if (attackerDuel != duel || !duel.has(attacker.getUniqueId())) {
                event.setCancelled(true);
            }
        }
    }

    // --------------------------------------------------------- restauration

    private void applySnapshotLater(Player player, Snapshot saved, long delay) {
        plugin.later(() -> {
            if (player.isOnline()) {
                applySnapshot(player, saved, true);
            }
        }, delay);
    }

    private void applySnapshot(Player player, Snapshot saved, boolean teleport) {
        player.getInventory().setContents(Snapshot.copy(saved.contents()));
        player.getInventory().setArmorContents(Snapshot.copy(saved.armor()));
        player.getInventory().setItemInOffHand(Snapshot.copy(saved.offhand()));
        player.setLevel(saved.level());
        player.setExp(saved.exp());
        player.setGameMode(saved.gameMode());
        player.setAllowFlight(saved.allowFlight());
        player.setFlying(saved.allowFlight() && saved.flying());
        player.setFoodLevel(20);
        player.setSaturation(5F);
        player.setFireTicks(0);
        player.setFallDistance(0F);
        double max = maxHealth(player);
        player.setHealth(Math.min(max, Math.max(1D, saved.health())));
        if (teleport && saved.location() != null && saved.location().getWorld() != null) {
            player.teleport(saved.location(), PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
    }

    private Snapshot snapshot(Player player) {
        return new Snapshot(
                Snapshot.copy(player.getInventory().getContents()),
                Snapshot.copy(player.getInventory().getArmorContents()),
                Snapshot.copy(player.getInventory().getItemInOffHand()),
                player.getLevel(),
                player.getExp(),
                player.getHealth(),
                player.getFoodLevel(),
                player.getGameMode(),
                player.getAllowFlight(),
                player.isFlying(),
                player.getLocation().clone());
    }

    private double maxHealth(Player player) {
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        return attribute == null ? 20D : attribute.getValue();
    }

    // ------------------------------------------------------------- divers

    void expire() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, DuelRequest>> iterator = requests.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, DuelRequest> entry = iterator.next();
            if (!entry.getValue().expired(now)) {
                continue;
            }
            iterator.remove();
            Player challenger = Bukkit.getPlayer(entry.getValue().challenger());
            if (challenger != null) {
                plugin.msg().send(challenger, "duel.expired");
            }
        }
    }

    void info(CommandSender sender) {
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&b&lDuels");
        plugin.msg().sendRaw(sender, "&7Duels en cours : &f" + activeCount());
        plugin.msg().sendRaw(sender, "&7Demandes en attente : &f" + requests.size());
        plugin.msg().sendRaw(sender, "&7Arene : " + (arena() == null ? "&cnon configuree" : "&aconfiguree"));
        plugin.msg().sendRaw(sender, "&f/duel <joueur> [mise] &8- &7defier un joueur (mise en argent optionnelle)");
        plugin.msg().sendRaw(sender, "&f/duel accept|deny [joueur] &8- &7repondre");
        plugin.msg().sendRaw(sender, "&f/duel leave &8- &7abandonner");
    }

    int activeCount() {
        return new HashSet<>(duels.values()).size();
    }

    boolean inDuel(UUID player) {
        return duels.containsKey(player);
    }

    void shutdown() {
        for (Duel duel : new HashSet<>(duels.values())) {
            removeDuel(duel);
            refundWagers(duel);
            Player first = Bukkit.getPlayer(duel.first());
            Player second = Bukkit.getPlayer(duel.second());
            if (first != null && first.isOnline()) {
                applySnapshot(first, duel.saved(duel.first()), true);
            }
            if (second != null && second.isOnline()) {
                applySnapshot(second, duel.saved(duel.second()), true);
            }
        }
        requests.clear();
        pendingRespawn.clear();
    }

    private record Arena(Location first, Location second) {
    }
}
