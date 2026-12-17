package com.nthcore.homes;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Teleportations securisees : delai, annulation, spawn et /rtp. */
public final class Teleports implements Listener {

    private final NTHCore plugin;
    private final HomesService homes;
    private final Map<UUID, Pending> pending = new HashMap<>();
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

    /** Teleportation immediate (spawn, reponse a /tpa). */
    public void teleportNow(Player player, Location destination, String successKey, Object... placeholders) {
        if (destination == null || destination.getWorld() == null) {
            plugin.msg().send(player, "homes.world-not-found");
            return;
        }
        cancelPending(player);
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
        World world = resolveRtpWorld(worldName);
        if (world == null) {
            plugin.msg().send(player, "homes.world-not-found");
            Fx.error(player);
            return false;
        }
        if (world.getEnvironment() == World.Environment.THE_END && !endOpen()) {
            plugin.msg().send(player, "homes.rtp.end-closed");
            Fx.error(player);
            return false;
        }
        plugin.msg().send(player, "homes.rtp.searching");
        int attempts = Math.max(1, plugin.cfg().homes().integer("rtp.attempts", 20));
        if (world.getEnvironment() == World.Environment.NETHER) {
            attempts = Math.max(attempts, 40);
        } else if (world.getEnvironment() == World.Environment.THE_END) {
            attempts = Math.max(attempts, 80);
        }
        Location safe = findSafe(world, minRadius(), maxRadius(), attempts);
        if (safe == null) {
            plugin.msg().send(player, "homes.rtp.failed");
            Fx.error(player);
            return false;
        }
        teleportNow(player, safe, "homes.rtp.teleported", "x", safe.getBlockX(), "z", safe.getBlockZ());
        rtpCooldowns.put(player.getUniqueId(), System.currentTimeMillis() + cooldownMs);
        return true;
    }

    /** /rtp = Overworld, /rtp nether, /rtp end, ou nom de monde explicite. */
    private World resolveRtpWorld(String input) {
        String key = input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
        if (key.isEmpty() || key.equals("monde") || key.equals("overworld")
                || key.equals("world") || key.equals("normal")) {
            return worldByEnvironment(World.Environment.NORMAL);
        }
        if (key.equals("nether") || key.equals("enfer") || key.equals("the_nether")) {
            return worldByEnvironment(World.Environment.NETHER);
        }
        if (key.equals("end") || key.equals("the_end") || key.equals("ender")) {
            return worldByEnvironment(World.Environment.THE_END);
        }
        return Bukkit.getWorld(input.trim());
    }

    private World worldByEnvironment(World.Environment environment) {
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() == environment) {
                return world;
            }
        }
        if (environment == World.Environment.NORMAL && !Bukkit.getWorlds().isEmpty()) {
            return Bukkit.getWorlds().get(0);
        }
        return null;
    }

    private int minRadius() {
        return Math.max(0, plugin.cfg().homes().integer("rtp.min-radius", 200));
    }

    private int maxRadius() {
        return Math.max(minRadius() + 1, plugin.cfg().homes().integer("rtp.max-radius", 2500));
    }

    public boolean endOpen() {
        return plugin.cfg().homes().bool("end.open", true);
    }

    public boolean setEndOpen(boolean open) {
        plugin.cfg().homes().raw().set("end.open", open);
        plugin.cfg().homes().save();
        return open;
    }

    private Location findSafe(World world, int minRadius, int maxRadius, int attempts) {
        int maxY = plugin.cfg().homes().integer("rtp.max-y", 200);
        World.Environment env = world.getEnvironment();
        if (env == World.Environment.NETHER) {
            maxY = Math.min(maxY, plugin.cfg().homes().integer("rtp.nether-max-y", 120));
        }
        int floorY = world.getMinHeight() + 2;
        List<Material> unsafe = new ArrayList<>();
        for (String raw : plugin.cfg().homes().strings("rtp.unsafe-blocks", List.of())) {
            Material material = Material.matchMaterial(raw);
            if (material != null) {
                unsafe.add(material);
            }
        }
        unsafe.add(Material.BEDROCK);
        Location spawn = world.getSpawnLocation();
        for (int attempt = 0; attempt < attempts; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2D;
            double distance = minRadius + random.nextDouble() * (maxRadius - minRadius);
            int x = spawn.getBlockX() + (int) Math.round(Math.cos(angle) * distance);
            int z = spawn.getBlockZ() + (int) Math.round(Math.sin(angle) * distance);
            int highest = Math.min(world.getHighestBlockYAt(x, z), maxY);
            if (env == World.Environment.NETHER) {
                // Le toit de bedrock est exclu par maxY : on descend jusqu'au premier sol sur.
                for (int y = highest; y > floorY; y--) {
                    Block ground = world.getBlockAt(x, y, z);
                    if (!ground.getType().isSolid() || unsafe.contains(ground.getType())) {
                        continue;
                    }
                    Block feet = world.getBlockAt(x, y + 1, z);
                    Block head = world.getBlockAt(x, y + 2, z);
                    if (!feet.isPassable() || !head.isPassable()
                            || unsafe.contains(feet.getType()) || unsafe.contains(head.getType())) {
                        continue;
                    }
                    Location location = new Location(world, x + 0.5D, y + 1D, z + 0.5D,
                            random.nextFloat() * 360F, 0F);
                    if (world.getWorldBorder().isInside(location)) {
                        return location;
                    }
                }
                continue;
            }
            int y = highest;
            if (y <= floorY || y > maxY) {
                continue;
            }
            Block ground = world.getBlockAt(x, y, z);
            if (!ground.getType().isSolid() || unsafe.contains(ground.getType())) {
                continue;
            }
            Block feet = world.getBlockAt(x, y + 1, z);
            Block head = world.getBlockAt(x, y + 2, z);
            if (!feet.isPassable() || !head.isPassable()
                    || unsafe.contains(feet.getType()) || unsafe.contains(head.getType())) {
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

    /** RTP automatique du premier spawn : rayon 2500 blocs par defaut. */
    public void firstJoinRtp(Player player) {
        if (!plugin.cfg().homes().bool("rtp.first-join.enabled", true)) {
            return;
        }
        World world = worldByEnvironment(World.Environment.NORMAL);
        if (world == null) {
            return;
        }
        int max = Math.max(minRadius() + 1,
                plugin.cfg().homes().integer("rtp.first-join.max-radius", 2500));
        int attempts = Math.max(60, plugin.cfg().homes().integer("rtp.attempts", 20) * 2);
        Location safe = findSafe(world, minRadius(), max, attempts);
        if (safe == null) {
            return;
        }
        player.setFallDistance(0F);
        player.teleport(safe, PlayerTeleportEvent.TeleportCause.PLUGIN);
        plugin.msg().send(player, "homes.rtp.first-join",
                "x", safe.getBlockX(), "z", safe.getBlockZ());
    }

    // --------------------------------------------------------------- events

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.hasPlayedBefore()
                || plugin.prefs().enabled(player.getUniqueId(), "first-rtp-done", false)) {
            return;
        }
        plugin.prefs().set(player.getUniqueId(), "first-rtp-done", "true");
        plugin.later(() -> {
            if (player.isOnline()) {
                firstJoinRtp(player);
            }
        }, 40L);
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent event) {
        if (endOpen() || event.getCause() != PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            return;
        }
        if (event.getTo() != null && event.getTo().getWorld() != null
                && event.getTo().getWorld().getEnvironment() == World.Environment.THE_END) {
            event.setCancelled(true);
            plugin.msg().send(event.getPlayer(), "homes.end.closed-enter");
            Fx.error(event.getPlayer());
        }
    }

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
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        cancelPending(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        cancelPending(event.getPlayer());
        pending.remove(uuid);
        cooldowns.remove(uuid);
        rtpCooldowns.remove(uuid);
    }

    public void shutdown() {
        for (Pending current : pending.values()) {
            current.task().cancel();
        }
        pending.clear();
        cooldowns.clear();
        rtpCooldowns.clear();
    }
}
