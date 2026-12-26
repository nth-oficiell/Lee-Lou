package com.churos.moderation;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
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

/** /sandbox [joueur|leave] : salle de test isolee pour verifier un comportement suspect. */
public final class SandboxCommand implements CommandExecutor, TabCompleter, Listener {

    private record Prev(Location location, GameModeHolder holder) {
    }

    private record GameModeHolder(org.bukkit.GameMode mode, boolean allowFlight, boolean flying) {
    }

    private final ChurosSMP plugin;
    private final Map<UUID, Prev> saved = new HashMap<>();
    private final Map<UUID, Prev> pendingReturn = new HashMap<>();

    public SandboxCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    private static boolean isLeave(String value) {
        return value.equalsIgnoreCase("leave") || value.equalsIgnoreCase("sortir")
                || value.equalsIgnoreCase("stop") || value.equalsIgnoreCase("quitter");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // Un joueur envoye en salle de test doit pouvoir en sortir meme sans la permission staff.
        if (args.length > 0 && isLeave(args[0]) && sender instanceof Player self
                && saved.containsKey(self.getUniqueId())) {
            exit(self);
            return true;
        }
        if (!sender.hasPermission("churos.mod.sandbox")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length > 0 && isLeave(args[0])) {
            if (!(sender instanceof Player player)) {
                plugin.msg().send(sender, "general.players-only");
                return true;
            }
            plugin.msg().send(player, "moderation.sandbox.none");
            return true;
        }
        if (!(sender instanceof Player staff)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (args.length >= 2 && isLeave(args[1])) {
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null || !target.isOnline()) {
                plugin.msg().send(staff, "general.target-offline");
                return true;
            }
            if (!saved.containsKey(target.getUniqueId())) {
                plugin.msg().send(staff, "moderation.sandbox.none");
                return true;
            }
            exit(target);
            plugin.msg().send(staff, "moderation.sandbox.freed", "player", target.getName());
            return true;
        }
        Player target = args.length == 0 ? staff : Bukkit.getPlayerExact(args[0]);
        if (target == null || !target.isOnline()) {
            plugin.msg().send(staff, "general.target-offline");
            return true;
        }
        World world = sandboxWorld();
        if (world == null) {
            plugin.msg().send(staff, "moderation.sandbox.world-error");
            return true;
        }
        int x = plugin.cfg().main().integer("sandbox.x", 0);
        int y = plugin.cfg().main().integer("sandbox.y", 100);
        int z = plugin.cfg().main().integer("sandbox.z", 0);
        buildRoom(world, x, y, z);
        if (!saved.containsKey(target.getUniqueId())) {
            saved.put(target.getUniqueId(), new Prev(target.getLocation().clone(),
                    new GameModeHolder(target.getGameMode(), target.getAllowFlight(), target.isFlying())));
        }
        target.setFireTicks(0);
        target.setFallDistance(0F);
        target.teleport(new Location(world, x + 0.5D, y, z + 0.5D));
        plugin.msg().send(target, "moderation.sandbox.teleported");
        if (!target.equals(staff)) {
            plugin.msg().send(staff, "moderation.sandbox.sent", "player", target.getName());
        }
        return true;
    }

    private World sandboxWorld() {
        String name = plugin.cfg().main().str("sandbox.world", "churos_sandbox").trim();
        if (!name.matches("[A-Za-z0-9_-]{1,40}")) {
            return null;
        }
        World world = Bukkit.getWorld(name);
        if (world == null) {
            try {
                world = new WorldCreator(name).type(WorldType.FLAT).generateStructures(false).createWorld();
            } catch (Exception e) {
                plugin.getLogger().warning("Monde sandbox impossible : " + e.getMessage());
            }
        }
        if (world != null) {
            world.setDifficulty(Difficulty.PEACEFUL);
            world.setTime(6000L);
            world.setStorm(false);
            world.setThundering(false);
            world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        }
        return world;
    }

    private void buildRoom(World world, int x, int y, int z) {
        int radius = 7;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean edge = Math.abs(dx) == radius || Math.abs(dz) == radius;
                if (edge) {
                    for (int dy = -1; dy <= 6; dy++) {
                        Material material = dy == -1 || dy == 6
                                ? Material.STONE : Material.BARRIER;
                        world.getBlockAt(x + dx, y + dy, z + dz).setType(material, false);
                    }
                } else {
                    for (int dy = 0; dy <= 5; dy++) {
                        world.getBlockAt(x + dx, y + dy, z + dz).setType(Material.AIR, false);
                    }
                    boolean light = (dx == -5 && dz == -5) || (dx == 5 && dz == -5)
                            || (dx == -5 && dz == 5) || (dx == 5 && dz == 5) || (dx == 0 && dz == 0);
                    world.getBlockAt(x + dx, y - 1, z + dz)
                            .setType(light ? Material.SEA_LANTERN : Material.SMOOTH_QUARTZ, false);
                }
            }
        }
    }

    private void exit(Player player) {
        Prev prev = saved.remove(player.getUniqueId());
        if (prev == null) {
            return;
        }
        player.setGameMode(prev.holder().mode());
        player.setAllowFlight(prev.holder().allowFlight());
        player.setFlying(prev.holder().allowFlight() && prev.holder().flying());
        if (prev.location() != null && prev.location().getWorld() != null) {
            player.teleport(prev.location());
        }
        pendingReturn.remove(player.getUniqueId());
        plugin.msg().send(player, "moderation.sandbox.left");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Prev prev = saved.remove(player.getUniqueId());
        if (prev != null) {
            restoreState(player, prev);
            pendingReturn.put(player.getUniqueId(), prev);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Prev prev = pendingReturn.remove(player.getUniqueId());
        if (prev != null) {
            restoreState(player, prev);
            if (prev.location() != null && prev.location().getWorld() != null) {
                plugin.later(() -> {
                    if (player.isOnline()) {
                        player.teleport(prev.location());
                        plugin.msg().send(player, "moderation.sandbox.left");
                    }
                }, 1L);
            }
            return;
        }
        String name = plugin.cfg().main().str("sandbox.world", "churos_sandbox").trim();
        if (!name.isEmpty() && player.getWorld().getName().equalsIgnoreCase(name)) {
            World main = Bukkit.getWorlds().get(0);
            plugin.later(() -> {
                if (player.isOnline()) {
                    player.teleport(main.getSpawnLocation());
                    plugin.msg().send(player, "moderation.sandbox.returned");
                }
            }, 20L);
        }
    }

    private void restoreState(Player player, Prev prev) {
        player.setGameMode(prev.holder().mode());
        player.setAllowFlight(prev.holder().allowFlight());
        player.setFlying(prev.holder().allowFlight() && prev.holder().flying());
    }

    /** Restaure tous les joueurs presents en salle de test (arret du module ou du serveur). */
    public void restoreAll() {
        for (UUID uuid : new ArrayList<>(saved.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                exit(player);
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
        if ("leave".startsWith(prefix)) {
            out.add("leave");
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(online.getName());
            }
        }
        return out;
    }
}
