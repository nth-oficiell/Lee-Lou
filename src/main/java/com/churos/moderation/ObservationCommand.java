package com.churos.moderation;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /observation <joueur|stop> : suivre un joueur suspect en spectateur invisible. */
public final class ObservationCommand implements CommandExecutor, TabCompleter, Listener {

    private record Prev(Location location, GameMode mode, boolean allowFlight, boolean flying) {
    }

    private final ChurosSMP plugin;
    private final Map<UUID, Prev> saved = new HashMap<>();
    private final Map<UUID, UUID> targets = new HashMap<>();
    private final Map<UUID, Prev> pendingRestore = new HashMap<>();

    public ObservationCommand(ChurosSMP plugin) {
        this.plugin = plugin;
        plugin.timer(this::follow, 20L, 20L);
    }

    private void follow() {
        for (Map.Entry<UUID, UUID> entry : new ArrayList<>(targets.entrySet())) {
            Player observer = Bukkit.getPlayer(entry.getKey());
            if (observer == null || !observer.isOnline()) {
                targets.remove(entry.getKey());
                Prev prev = saved.remove(entry.getKey());
                if (prev != null) {
                    pendingRestore.put(entry.getKey(), prev);
                }
                continue;
            }
            Player target = Bukkit.getPlayer(entry.getValue());
            if (target == null || !target.isOnline()) {
                exit(observer);
                continue;
            }
            if (!observer.getWorld().equals(target.getWorld())
                    || observer.getLocation().distanceSquared(target.getLocation()) > 64D) {
                observer.teleport(target.getLocation());
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.mod.observe")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (args.length == 0) {
            if (targets.containsKey(player.getUniqueId())) {
                exit(player);
            } else {
                plugin.msg().send(player, "general.usage", "usage", "/observation <joueur|stop>");
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("stop") || sub.equals("leave") || sub.equals("quitter")) {
            if (!targets.containsKey(player.getUniqueId())) {
                plugin.msg().send(player, "moderation.observe.none");
                return true;
            }
            exit(player);
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null || !target.isOnline()) {
            plugin.msg().send(player, "general.target-offline");
            return true;
        }
        if (target.equals(player)) {
            plugin.msg().send(player, "moderation.observe.self");
            return true;
        }
        if (!targets.containsKey(player.getUniqueId())) {
            saved.put(player.getUniqueId(), new Prev(player.getLocation().clone(), player.getGameMode(),
                    player.getAllowFlight(), player.isFlying()));
            player.setGameMode(GameMode.SPECTATOR);
        }
        targets.put(player.getUniqueId(), target.getUniqueId());
        player.teleport(target.getLocation());
        plugin.msg().send(player, "moderation.observe.start", "player", target.getName());
        return true;
    }

    private void exit(Player player) {
        targets.remove(player.getUniqueId());
        Prev prev = saved.remove(player.getUniqueId());
        if (prev == null) {
            return;
        }
        player.setGameMode(prev.mode());
        player.setAllowFlight(prev.allowFlight());
        player.setFlying(prev.allowFlight() && prev.flying());
        if (prev.location() != null && prev.location().getWorld() != null) {
            player.teleport(prev.location());
        }
        plugin.msg().send(player, "moderation.observe.stop");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        targets.remove(player.getUniqueId());
        Prev prev = saved.remove(player.getUniqueId());
        if (prev != null) {
            restoreState(player, prev);
            pendingRestore.put(player.getUniqueId(), prev);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Prev prev = pendingRestore.remove(player.getUniqueId());
        if (prev == null) {
            return;
        }
        restoreState(player, prev);
        if (prev.location() != null && prev.location().getWorld() != null) {
            plugin.later(() -> {
                if (player.isOnline()) {
                    player.teleport(prev.location());
                    plugin.msg().send(player, "moderation.observe.stop");
                }
            }, 1L);
        }
    }

    private void restoreState(Player player, Prev prev) {
        player.setGameMode(prev.mode());
        player.setAllowFlight(prev.allowFlight());
        player.setFlying(prev.allowFlight() && prev.flying());
    }

    /** Restaure toutes les observations en cours (arret du module ou du serveur). */
    public void restoreAll() {
        for (UUID uuid : new ArrayList<>(new java.util.HashSet<>(targets.keySet()))) {
            Player observer = Bukkit.getPlayer(uuid);
            if (observer != null && observer.isOnline()) {
                exit(observer);
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if ("stop".startsWith(prefix)) {
            out.add("stop");
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(online.getName());
            }
        }
        return out;
    }
}
