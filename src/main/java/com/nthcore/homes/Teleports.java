package com.nthcore.homes;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Teleportations securisees : delai, annulation, /back, spawn et /rtp. */
public final class Teleports implements Listener {

    private final NTHCore plugin;
    private final HomesService homes;
    private final Map<UUID, Pending> pending = new HashMap<>();
    private final Map<UUID, Deque<Location>> history = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> rtpCooldowns = new HashMap<>();
    private final Random random = new Random();

    private record Pending(BukkitTask task, Location destination, String successKey, Object[] placeholders) {
    }

    public Teleports(NTHCore plugin, HomesService homes) {
        this.plugin = plugin;
        this.homes = homes;
    }

    // ------------------------------------------------------------- teleports

    public boolean teleport(Player player, Location destination, String successKey, Object... placeholders) {
        if (destination == null || destination.getWorld() == null) {
            plugin.msg().send(player, "homes.world-not-found");
            Fx.error(player);
            return false;
        }
        long now = System.currentTimeMillis();
        int cooldownSeconds = plugin.cfg().homes().integer("homes.teleport-cooldown", 5);
        long until = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now < until && !player.hasPermission("nthcore.admin")) {
            plugin.msg().send(player, "general.cooldown", "time", Text.duration(until - now));
            Fx.error(player);
            return false;
        }
        int delay = Math.max(0, plugin.cfg().homes().integer("homes.teleport-delay", 3));
        cancelPending(player);
        pushBack(player, player.getLocation());
        if (delay == 0) {
            finish(player, destination, successKey, placeholders);
            return true;
        }
        UUID uuid = player.getUniqueId();
        BukkitTask task = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Pending current = pending.remove(uuid);
            if (current == null || !player.isOnline()) {
                return;
            }
            finish(player, current.destination(), current.successKey(), current.placeholders());
        }, delay * 20L);
        pending.put(uuid, new Pending(task, destination.clone(), successKey, placeholders));
        plugin.msg().send(player, "homes.teleport.delay", "time", Text.duration(delay * 1000L));
        Fx.actionBar(player, "&7Téléportation dans &b" + delay + "s");
        return true;
    }

    /** Teleportation immediate (spawn, /back, reponse a /tpa). */
    public void teleportNow(Player player, Location destination, String successKey, Object... placeholders) {
        if (destination == null || destination.getWorld() == null) {
            plugin.msg().send(player, "homes.world-not-found");
            return;
        }
        cancelPending(player);
        pushBack(player, player.getLocation());
        finish(player, destination, successKey, placeholders);
    }

    private void finish(Player player, Location destination, String successKey, Object[] placeholders) {
        player.setFallDistance(0F);
        player.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN);
        int cooldownSeconds = Math.max(0, plugin.cfg().homes().integer("homes.teleport-cooldown", 5));
        cooldowns.put(player.getUniqueId(), System.currentTimeMillis() + cooldownSeconds * 1000L);
        if (successKey != null) {
            plugin.msg().send(player, successKey, placeholders);
        }
        Fx.success(player);
    }

    private void cancelPending(Player player) {
        Pending current = pending.remove(player.getUniqueId());
        if (current != null) {
            current.task().cancel();
        }
    }

    // ------------------------------------------------------------------ back

    public void pushBack(Player player, Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        int size = Math.max(1, plugin.cfg().homes().integer("back.history-size", 5));
        Deque<Location> stack = history.computeIfAbsent(player.getUniqueId(), key -> new ArrayDeque<>());
        stack.addFirst(location.clone());
        while (stack.size() > size) {
            stack.removeLast();
        }
    }

    public boolean back(Player player) {
        Deque<Location> stack = history.get(player.getUniqueId());
        if (stack == null || stack.isEmpty()) {
            plugin.msg().send(player, "homes.back.none");
            Fx.error(player);
            return false;
        }
        Location target = stack.removeFirst();
        if (target.getWorld() == null) {
            plugin.msg().send(player, "homes.world-not-found");
            Fx.error(player);
            return false;
        }
        pushBack(player, player.getLocation());
        player.setFallDistance(0F);
        player.teleport(target, PlayerTeleportEvent.TeleportCause.PLUGIN);
        plugin.msg().send(player, "homes.back.teleported");
        Fx.success(player);
        return true;
    }

    // ----------------------------------------------------------------- spawn

    public Location spawnLocation() {
        var conf = plugin.cfg().homes();
        String worldName = conf.str("spawn.world", "");
        if (!worldName.isBlank()) {
            World world = Bukkit.getWorld(worldName);
            if (world != null) {
                return new Location(world,
                        conf.dec("spawn.x", world.getSpawnLocation().getX()),
                        conf.dec("spawn.y", world.getSpawnLocation().getY()),
                        conf.dec("spawn.z", world.getSpawnLocation().getZ()),
                        (float) conf.dec("spawn.yaw", 0D),
                        (float) conf.dec("spawn.pitch", 0D));
            }
        }
        List<World> worlds = Bukkit.getWorlds();
        if (worlds.isEmpty()) {
            return null;
        }
        return worlds.get(0).getSpawnLocation();
    }

    public void setSpawn(Player player) {
        var conf = plugin.cfg().homes();
        Location location = player.getLocation();
        conf.raw().set("spawn.world", location.getWorld().getName());
        conf.raw().set("spawn.x", location.getX());
        conf.raw().set("spawn.y", location.getY());
        conf.raw().set("spawn.z", location.getZ());
        conf.raw().set("spawn.yaw", (double) location.getYaw());
        conf.raw().set("spawn.pitch", (double) location.getPitch());
        conf.save();
        plugin.msg().send(player, "homes.spawn.set");
        Fx.success(player);
    }

    public boolean teleportSpawn(Player player) {
        Location spawn = spawnLocation();
        if (spawn == null) {
            plugin.msg().send(player, "homes.spawn.not-set");
            Fx.error(player);
            return false;
        }
        return teleport(player, spawn, "homes.spawn.teleported");
    }

    // ------------------------------------------------------------------- rtp

    public boolean rtp(Player player, String worldName) {
        long now = System.currentTimeMillis();
        long cooldownMs = Math.max(0, plugin.cfg().homes().integer("rtp.cooldown", 60)) * 1000L;
        long until = rtpCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now < until && !player.hasPermission("nthcore.admin")) {
            plugin.msg().send(player, "homes.rtp.cooldown", "time", Text.duration(until - now));
            Fx.error(player);
            return false;
        }
        World world = worldName == null || worldName.isBlank() ? player.getWorld() : Bukkit.getWorld(worldName);
        if (world == null) {
            plugin.msg().send(player, "homes.world-not-found");
            Fx.error(player);
            return false;
        }
        if (plugin.cfg().homes().bool("rtp.overworld-only", true)
                && world.getEnvironment() != World.Environment.NORMAL) {
            plugin.msg().sendRaw(player, plugin.msg().prefix()
                    + "&cLa téléportation aléatoire est réservée à l'Overworld.");
            Fx.error(player);
            return false;
        }
        plugin.msg().send(player, "homes.rtp.searching");
        Location safe = findSafe(world);
        if (safe == null) {
            plugin.msg().send(player, "homes.rtp.failed");
            Fx.error(player);
            return false;
        }
        teleportNow(player, safe, "homes.rtp.teleported", "x", safe.getBlockX(), "z", safe.getBlockZ());
        rtpCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
        return true;
    }

    private Location findSafe(World world) {
        int attempts = Math.max(1, plugin.cfg().homes().integer("rtp.attempts", 20));
        int minRadius = Math.max(0, plugin.cfg().homes().integer("rtp.min-radius", 200));
        int maxRadius = Math.max(minRadius + 1, plugin.cfg().homes().integer("rtp.max-radius", 3000));
        int maxY = plugin.cfg().homes().integer("rtp.max-y", 200);
        List<Material> unsafe = new ArrayList<>();
        for (String raw : plugin.cfg().homes().strings("rtp.unsafe-blocks", List.of())) {
            Material material = Material.matchMaterial(raw);
            if (material != null) {
                unsafe.add(material);
            }
        }
        Location spawn = world.getSpawnLocation();
        for (int attempt = 0; attempt < attempts; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2D;
            double distance = minRadius + random.nextDouble() * (maxRadius - minRadius);
            int x = spawn.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            int z = spawn.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            if (!world.isChunkLoaded(x >> 4, z >> 4) && !world.isChunkGenerated(x >> 4, z >> 4)) {
                // Le chunk sera genere par getHighestBlockYAt, c'est le prix d'un RTP fiable.
            }
            int y = Math.min(world.getHighestBlockYAt(x, z), maxY);
            if (y <= world.getMinHeight() + 2 || y >= maxY) {
                continue;
            }
            var ground = world.getBlockAt(x, y, z);
            if (!ground.getType().isSolid() || unsafe.contains(ground.getType())) {
                continue;
            }
            var feet = ground.getRelative(0, 1, 0);
            var head = ground.getRelative(0, 2, 0);
            if (!feet.isPassable() || !head.isPassable()) {
                continue;
            }
            if (unsafe.contains(feet.getType()) || unsafe.contains(head.getType())) {
                continue;
            }
            Location location = new Location(world, x + 0.5D, y + 1D, z + 0.5D,
                    random.nextFloat() * 360F, 0F);
            if (!world.getWorldBorder().isInside(location)) {
                continue;
            }
            return location;
        }
        return null;
    }

    // --------------------------------------------------------------- events

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Pending current = pending.get(event.getPlayer().getUniqueId());
        if (current == null || !event.hasChangedPosition()) {
            return;
        }
        if (!plugin.cfg().homes().bool("homes.cancel-on-move", true)) {
            return;
        }
        cancelPending(event.getPlayer());
        plugin.msg().send(event.getPlayer(), "homes.teleport.cancelled");
        Fx.error(event.getPlayer());
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Pending current = pending.get(player.getUniqueId());
        if (current == null) {
            return;
        }
        if (plugin.cfg().homes().bool("homes.cancel-on-damage", true)) {
            cancelPending(player);
            plugin.msg().send(player, "homes.teleport.cancelled");
            Fx.error(player);
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN) {
            return;
        }
        Player player = event.getPlayer();
        if (pending.containsKey(player.getUniqueId())) {
            cancelPending(player);
        }
        pushBack(player, event.getFrom());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        cancelPending(player);
        pushBack(player, player.getLocation());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        cancelPending(event.getPlayer());
        pending.remove(uuid);
        history.remove(uuid);
        cooldowns.remove(uuid);
        rtpCooldowns.remove(uuid);
    }

    public void shutdown() {
        for (Pending current : pending.values()) {
            current.task().cancel();
        }
        pending.clear();
        history.clear();
        cooldowns.clear();
        rtpCooldowns.clear();
    }
}
