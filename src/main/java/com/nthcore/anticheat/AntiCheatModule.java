package com.nthcore.anticheat;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Matrix, l'anti-triche de Matrix SMP : mouvement, portee, clics, minage,
 * scaffold, cadence de paquets et donnees de deplacement impossibles.
 *
 * <p>Ce n'est pas un anticheat packet-level : il ne voit pas les paquets du
 * client et ne peut donc pas garantir le blocage de tous les cheats ou de
 * leurs contournements. Fly, Speed et les packets invalides provoquent un
 * setback ; les autres detections alertent le staff. Un kick automatique
 * optionnel existe (anticheat.auto-kick). La permission nthcore.ac.bypass
 * n'est accordee a personne par defaut, meme aux operateurs.</p>
 */
public final class AntiCheatModule implements Module, Listener {

    private static final long GRACE_MILLIS = 3000L;

    private final NTHCore plugin;
    private final Map<UUID, PlayerData> players = new HashMap<>();

    public AntiCheatModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "anticheat";
    }

    @Override
    public void enable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.command("ac", new AcCommand(plugin, this));
        plugin.command("sus", new SusCommand(plugin, this));
        plugin.timer(this::decay, 100L, 100L);
    }

    @Override
    public void disable() {
        players.clear();
    }

    @Override
    public String status() {
        return players.size() + " joueur(s) suivi(s), " + flagged() + " signale(s)";
    }

    public NTHCore plugin() {
        return plugin;
    }

    public boolean enabled() {
        return plugin.cfg().main().bool("anticheat.enabled", true);
    }

    public int checkCount() {
        return CheckType.values().length;
    }

    public int flagged() {
        int count = 0;
        for (PlayerData data : players.values()) {
            if (data.totalViolations() > 0) {
                count++;
            }
        }
        return count;
    }

    PlayerData data(Player player) {
        return players.computeIfAbsent(player.getUniqueId(), key -> new PlayerData());
    }

    PlayerData data(UUID uuid) {
        return players.get(uuid);
    }

    PlayerData dataOrCreate(Player player) {
        return data(player);
    }

    private void decay() {
        for (PlayerData data : players.values()) {
            data.decay();
        }
    }

    /** Enregistre une violation et alerte le staff (au plus une fois par delai). */
    void flag(Player player, CheckType type, String info) {
        if (!enabled() || player.hasPermission("nthcore.ac.bypass")) {
            return;
        }
        PlayerData data = data(player);
        data.increment(type);
        data.lastInfo(type, info);
        data.logFlag(type, info);
        int total = data.totalViolations();
        int kickAfter = Math.max(5, plugin.cfg().main().integer("anticheat.kick-after", 40));
        if (plugin.cfg().main().bool("anticheat.auto-kick", false)
                && total >= kickAfter && !data.punished()) {
            data.punished(true);
            player.kick(Component.text("Anti-triche : trop de violations (" + total + ")"));
            return;
        }
        if (!plugin.cfg().main().bool("anticheat.alerts", true) || !data.alerts()) {
            return;
        }
        long now = System.currentTimeMillis();
        long cooldown = Math.max(1, plugin.cfg().main().integer("anticheat.alert-cooldown-seconds", 5)) * 1000L;
        if (now - data.lastAlert(type) < cooldown) {
            return;
        }
        data.alertAt(type, now);
        // Toujours tracer dans la console : un staff seul en jeu voit le cheat.
        plugin.getLogger().warning("[Matrix] " + player.getName() + " (" + player.getPing()
                + "ms) » " + type.display() + " (" + info + ") total=" + total);
        String message = plugin.msg().prefix() + "&c[Matrix] &f" + player.getName()
                + " &8(&7" + player.getPing() + "ms&8) &7» &c" + type.display()
                + " &8(" + info + ")";
        for (Player staff : plugin.getServer().getOnlinePlayers()) {
            if (!staff.hasPermission("nthcore.ac.alerts")) {
                continue;
            }
            // Un admin qui teste doit voir ses propres alertes.
            if (staff.equals(player) && !player.hasPermission("nthcore.ac.admin")) {
                continue;
            }
            staff.sendMessage(message);
        }
    }

    private boolean grace(Player player, PlayerData data) {
        return System.currentTimeMillis() < data.graceUntil();
    }

    private boolean exemptMovement(Player player) {
        GameMode mode = player.getGameMode();
        return player.getAllowFlight() || mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR
                || player.isGliding() || player.isInsideVehicle() || player.isDead()
                || player.hasPotionEffect(PotionEffectType.SLOW_FALLING)
                || player.hasPotionEffect(PotionEffectType.LEVITATION);
    }

    private boolean inLiquidOrClimbable(Player player) {
        Material feet = player.getLocation().getBlock().getType();
        Material below = player.getLocation().clone().subtract(0D, 0.2D, 0D).getBlock().getType();
        return feet == Material.WATER || feet == Material.LAVA || below == Material.WATER
                || feet == Material.COBWEB || below == Material.COBWEB
                || feet == Material.POWDER_SNOW || below == Material.POWDER_SNOW
                || Tag.CLIMBABLE.isTagged(feet) || Tag.CLIMBABLE.isTagged(below);
    }

    /**
     * Bloc sur lequel on peut reellement se tenir, d'apres sa forme de
     * collision serveur (plaques, rails, tapis comptent ; air, eau, panneaux non).
     */
    private boolean standable(Block block) {
        Material type = block.getType();
        if (type.isAir() || type == Material.WATER || type == Material.LAVA) {
            return false;
        }
        if (type.isSolid() || type == Material.SCAFFOLDING || type == Material.LILY_PAD) {
            return true;
        }
        return !block.getCollisionShape().getBoundingBoxes().isEmpty();
    }

    /**
     * Sol verifie cote serveur : ne depend pas du onGround envoye par le
     * client. La plage couvre aussi les barrieres et murets (1,5 bloc).
     */
    private boolean solidGround(Location location) {
        for (double depth = 0.05D; depth <= 1.55D; depth += 0.3D) {
            if (standable(location.clone().subtract(0D, depth, 0D).getBlock())) {
                return true;
            }
        }
        return false;
    }

    /** Un support existe-t-il dans la colonne sous les pieds ? */
    private boolean hasSupportNear(Location location, int depth) {
        for (int step = 1; step <= depth; step++) {
            if (standable(location.clone().subtract(0D, step, 0D).getBlock())) {
                return true;
            }
        }
        return false;
    }

    private boolean onSlippery(Player player) {
        Material below = player.getLocation().clone().subtract(0D, 0.3D, 0D).getBlock().getType();
        return below == Material.ICE || below == Material.PACKED_ICE
                || below == Material.BLUE_ICE || below == Material.FROSTED_ICE
                || below == Material.SLIME_BLOCK;
    }

    private double speedLimit(Player player) {
        double limit = plugin.cfg().main().dec("anticheat.max-speed-per-tick", 0.44D);
        PotionEffect speed = player.getPotionEffect(PotionEffectType.SPEED);
        if (speed != null) {
            limit *= 1D + 0.2D * (speed.getAmplifier() + 1);
        }
        return Math.max(0.15D, limit);
    }

    private void setback(Player player, PlayerData data, Location location) {
        if (!plugin.cfg().main().bool("anticheat.setback", true)) {
            return;
        }
        Location target = location != null ? location : data.lastGround();
        if (target == null || target.getWorld() == null) {
            return;
        }
        player.teleport(target, PlayerTeleportEvent.TeleportCause.PLUGIN);
        player.setFallDistance(0F);
        data.speedTicks(0);
        data.ascendingTicks(0);
    }

    // ------------------------------------------------------------- mouvement

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!enabled() || !event.hasChangedPosition()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }

        // BadPackets : position ou rotation impossible envoyee par le client.
        if (!Double.isFinite(to.getX()) || !Double.isFinite(to.getY()) || !Double.isFinite(to.getZ())
                || !Double.isFinite(to.getYaw()) || !Double.isFinite(to.getPitch())
                || Math.abs(to.getPitch()) > 90.01D) {
            flag(player, CheckType.BADPACKETS, "rotation ou position invalide");
            event.setTo(from);
            return;
        }

        boolean ground = solidGround(to);
        if (ground) {
            data.lastGround(to.clone());
            data.ascendingTicks(0);
            data.hoverTicks(0);
            data.fallArmed(false);
        }
        if (player.getFallDistance() > 3F) {
            data.fallArmed(true);
        }
        if (inLiquidOrClimbable(player) || exemptMovement(player) || grace(player, data)) {
            double liquidDx = to.getX() - from.getX();
            double liquidDz = to.getZ() - from.getZ();
            if (inLiquidOrClimbable(player) && ground && !player.isSwimming()
                    && !player.isFlying()
                    && Math.sqrt(liquidDx * liquidDx + liquidDz * liquidDz) > 0.08D) {
                flag(player, CheckType.JESUS, "marche sur un liquide");
                setback(player, data, from);
            }
            data.ascendingTicks(0);
            data.speedTicks(0);
            data.lastLocation(to.clone());
            return;
        }

        // Recul : tolerance d'une seconde apres des degats (knockback legitime).
        long now = System.currentTimeMillis();
        if (now < data.knockbackUntil()) {
            data.ascendingTicks(0);
            data.speedTicks(0);
            data.hoverTicks(0);
            data.lastLocation(to.clone());
            return;
        }

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double dy = to.getY() - from.getY();
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        // BadPackets : saut de position impossible en un seul tick.
        if (horizontal > 12D || dy > 4D) {
            flag(player, CheckType.BADPACKETS,
                    String.format(Locale.ROOT, "deplacement %.1f b/t", Math.max(horizontal, Math.abs(dy))));
            setback(player, data, from);
            return;
        }

        // Fly : montee ou vol stationnaire anormal, sans support legitime.
        if (!ground) {
            if (dy >= -0.02D) {
                data.ascendingTicks(data.ascendingTicks() + 1);
            } else {
                data.ascendingTicks(data.ascendingTicks() - 2);
            }
            int flyTicks = Math.max(6, plugin.cfg().main().integer("anticheat.fly-ticks", 12));
            if (!onSlippery(player) && data.ascendingTicks() > flyTicks) {
                flag(player, CheckType.FLY, String.format(Locale.ROOT, "montee dy=%.2f", dy));
                setback(player, data, from);
                data.ascendingTicks(0);
            }
            // Vol stationnaire : rien sous les pieds et aucune chute reelle.
            if (Math.abs(dy) < 0.05D && !hasSupportNear(to, 4)) {
                data.hoverTicks(data.hoverTicks() + 1);
            } else {
                data.hoverTicks(0);
            }
            int hoverTicks = Math.max(8, plugin.cfg().main().integer("anticheat.hover-ticks", 25));
            if (data.hoverTicks() > hoverTicks) {
                flag(player, CheckType.FLY, "vol stationnaire");
                setback(player, data, from);
                data.hoverTicks(0);
            }
        } else {
            data.ascendingTicks(0);
            data.hoverTicks(0);
        }

        // Speed : distance horizontale trop elevee plusieurs ticks de suite.
        if (!ground || onSlippery(player) || player.isSwimming()) {
            data.speedTicks(0);
        } else if (horizontal > speedLimit(player)) {
            data.speedTicks(data.speedTicks() + 1);
        } else {
            data.speedTicks(data.speedTicks() - 1);
        }
        if (data.speedTicks() >= 6) {
            flag(player, CheckType.SPEED, String.format(Locale.ROOT, "%.2f b/t", horizontal));
            setback(player, data, from);
            data.speedTicks(0);
        }

        // Timer : cadence de deplacement superieure a ce que le serveur produit.
        data.recordMove(now);
        int maxMoves = Math.max(25, plugin.cfg().main().integer("anticheat.max-moves-per-5s", 130));
        int moves = data.movesInFiveSeconds(now);
        if (moves > maxMoves) {
            flag(player, CheckType.TIMER, moves + " mouvements/5 s");
            data.clearMoves();
        }
        data.lastLocation(to.clone());
    }

    /** Recul, explosion ou projectile : on laisse une seconde au joueur. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            data(player).knockbackUntil(System.currentTimeMillis() + 1000L);
        }
    }

    // ---------------------------------------------------------------- combat

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!enabled() || !(event.getDamager() instanceof Player attacker)
                || !(event.getEntity() instanceof Player victim) || attacker.equals(victim)) {
            return;
        }
        if (attacker.getGameMode() != GameMode.SURVIVAL && attacker.getGameMode() != GameMode.ADVENTURE) {
            return;
        }
        PlayerData data = data(attacker);
        long now = System.currentTimeMillis();
        data.attack(now);
        data.click(now);
        checkCps(attacker, data);
        Location eyes = attacker.getEyeLocation();
        Location targetEyes = victim.getEyeLocation();
        double distance = eyes.distance(targetEyes);
        double adjusted = Math.max(0D, distance - 0.35D);
        data.addReach(adjusted);
        data.hit(victim.getUniqueId(), now);

        // Petite tolerance de latence pour eviter de flag les joueurs a ping eleve.
        double maxReach = plugin.cfg().main().dec("anticheat.max-reach", 3.6D)
                + Math.min(0.35D, Math.max(0, attacker.getPing()) / 1000D * 0.08D);
        if (adjusted > maxReach) {
            flag(attacker, CheckType.REACH, String.format(Locale.ROOT, "%.2f blocs", distance));
            event.setCancelled(true);
        }

        Vector toTarget = targetEyes.toVector().subtract(eyes.toVector());
        if (toTarget.lengthSquared() > 0.0001D) {
            double dot = eyes.getDirection().normalize().dot(toTarget.normalize());
            if (dot < 0.35D && distance > 1.8D) {
                flag(attacker, CheckType.KILLAURA, String.format(Locale.ROOT, "angle=%.2f", dot));
                event.setCancelled(true);
            }
        }
        if (data.distinctTargets() >= 3) {
            flag(attacker, CheckType.KILLAURA, "3 cibles en 400 ms");
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(PlayerInteractEvent event) {
        if (!enabled() || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_AIR && action != Action.LEFT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        // Un clic d'attaque est deja compte dans onAttack : evite le doublon.
        if (now - data.lastAttackAt() < 40L) {
            return;
        }
        data.click(now);
        checkCps(player, data);
    }

    private void checkCps(Player player, PlayerData data) {
        int maxCps = Math.max(4, plugin.cfg().main().integer("anticheat.max-cps", 16));
        if (data.cps() > maxCps && data.clickSamples() >= 8 && data.intervalDeviation() < 15D) {
            flag(player, CheckType.AUTOCLICKER,
                    "cps=" + data.cps() + ", ecart=" + String.format(Locale.ROOT, "%.1f", data.intervalDeviation()));
        }
    }

    // ------------------------------------------------------------------ blocs

    @EventHandler
    public void onBlockDamage(BlockDamageEvent event) {
        if (!enabled() || event.getInstaBreak()) {
            return;
        }
        PlayerData data = data(event.getPlayer());
        if (data.breakStartedAt() == 0L || data.breakBlock() == null
                || !data.breakBlock().equals(event.getBlock().getLocation())) {
            data.startBreak(event.getBlock().getType(), event.getBlock().getLocation(),
                    System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!enabled()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        long now = System.currentTimeMillis();
        data.broken();
        data.recordBreak(now);
        long started = data.breakStartedAt();
        Material material = data.breakMaterial();
        Location blockLocation = data.breakBlock();
        if (started > 0L && material == event.getBlock().getType() && blockLocation != null
                && blockLocation.equals(event.getBlock().getLocation())) {
            long elapsed = now - started;
            float hardness = material.getHardness();
            if (hardness > 0.3F && elapsed < 45L) {
                flag(player, CheckType.FASTBREAK, elapsed + " ms, durete " + hardness);
            }
        }
        data.clearBreak();
        if (data.breaksInSecond() > 12) {
            flag(player, CheckType.NUKER, data.breaksInSecond() + " blocs/s");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        if (!enabled() || !event.isFlying()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.getAllowFlight() && player.getGameMode() != GameMode.CREATIVE
                && player.getGameMode() != GameMode.SPECTATOR) {
            flag(player, CheckType.FLY, "vol force");
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!enabled()) {
            return;
        }
        Player player = event.getPlayer();
        PlayerData data = data(player);
        data.placed();
        data.recordPlace(System.currentTimeMillis());
        Location location = player.getLocation();
        if (event.getBlockPlaced().getY() <= location.getBlockY()
                && location.getPitch() < -55F && data.placesInSecond() > 6) {
            flag(player, CheckType.SCAFFOLD, data.placesInSecond() + " blocs/s sous les pieds");
        }
        if (data.placesInSecond() > 14) {
            flag(player, CheckType.FASTPLACE, data.placesInSecond() + " blocs/s");
        }
    }

    // ------------------------------------------------------------------ divers

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFall(EntityDamageEvent event) {
        if (!enabled() || event.getCause() != EntityDamageEvent.DamageCause.FALL
                || !(event.getEntity() instanceof Player player)) {
            return;
        }
        PlayerData data = data(player);
        if (data.fallArmed() && (event.isCancelled() || event.getFinalDamage() <= 0D)) {
            flag(player, CheckType.NOFALL, "chute annulee");
        }
        data.fallArmed(false);
    }

    @EventHandler
    public void onResurrect(EntityResurrectEvent event) {
        if (!event.isCancelled() && event.getEntity() instanceof Player player) {
            data(player).totem();
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        data(player).death();
        Player killer = player.getKiller();
        if (killer != null && !killer.equals(player)) {
            data(killer).kill();
        }
        data(player).fallArmed(false);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        PlayerData data = data(event.getPlayer());
        data.graceUntil(System.currentTimeMillis() + GRACE_MILLIS);
        data.lastGround(event.getPlayer().getLocation().clone());
        data.lastLocation(event.getPlayer().getLocation().clone());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        players.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerData data = data(event.getPlayer());
        data.graceUntil(System.currentTimeMillis() + GRACE_MILLIS);
        data.ascendingTicks(0);
        data.speedTicks(0);
        data.lastGround(event.getTo() == null ? null : event.getTo().clone());
        data.lastLocation(event.getTo() == null ? null : event.getTo().clone());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        data(event.getPlayer()).graceUntil(System.currentTimeMillis() + GRACE_MILLIS);
    }
}
