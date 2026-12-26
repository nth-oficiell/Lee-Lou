package com.churos.events;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import com.churos.shards.ShardsModule;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Evenements serveur : meteorite (cratere a minerais) et invasion de monstres. */
public final class EventModule implements Module, Listener {

    private static final String INVASION_TAG = "churos_invasion";

    private final ChurosSMP plugin;
    private final Set<UUID> invasionMobs = new HashSet<>();
    private BukkitTask invasionTask;
    private long invasionEndsAt;

    public EventModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "events";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("event", new EventCommand(plugin, this));
    }

    @Override
    public void disable() {
        if (invasionTask != null) {
            invasionTask.cancel();
            invasionTask = null;
        }
        for (UUID uuid : new ArrayList<>(invasionMobs)) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) {
                entity.remove();
            }
        }
        invasionMobs.clear();
    }

    @Override
    public String status() {
        return invasionMobs.isEmpty() ? "aucun evenement actif" : "invasion en cours (" + invasionMobs.size() + " monstre(s))";
    }

    // ------------------------------------------------------------- meteorite

    public boolean meteorite(CommandSender sender) {
        World world;
        int x;
        int z;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (sender instanceof Player player) {
            world = player.getWorld();
            double angle = rnd.nextDouble(0D, Math.PI * 2D);
            int dist = rnd.nextInt(20, 41);
            x = player.getLocation().getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            z = player.getLocation().getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
        } else {
            if (Bukkit.getWorlds().isEmpty()) {
                return false;
            }
            world = Bukkit.getWorlds().get(0);
            Location spawn = world.getSpawnLocation();
            x = spawn.getBlockX() + rnd.nextInt(-40, 41);
            z = spawn.getBlockZ() + rnd.nextInt(-40, 41);
        }
        if (world == null) {
            return false;
        }
        Location center = new Location(world, x, world.getHighestBlockYAt(x, z), z);
        if (!world.getWorldBorder().isInside(center)) {
            return false;
        }
        int radius = Math.max(2, Math.min(8, plugin.cfg().main().integer("events.meteorite.radius", 4)));
        List<Material> ores = new ArrayList<>();
        for (String raw : plugin.cfg().main().strings("events.meteorite.ores",
                List.of("DIAMOND_ORE", "EMERALD_ORE", "GOLD_ORE", "IRON_ORE", "ANCIENT_DEBRIS"))) {
            Material material = Material.matchMaterial(raw);
            if (material != null) {
                ores.add(material);
            }
        }
        if (ores.isEmpty()) {
            ores.add(Material.IRON_ORE);
        }
        int centerY = center.getBlockY();
        int minY = world.getMinHeight();
        int maxY = world.getMaxHeight() - 1;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    if (dx * dx + dy * dy + dz * dz > radius * radius) {
                        continue;
                    }
                    int by = centerY + dy;
                    if (by < minY || by > maxY) {
                        continue;
                    }
                    org.bukkit.block.Block block = world.getBlockAt(x + dx, by, z + dz);
                    Material current = block.getType();
                    if (current == Material.BEDROCK || current == Material.BARRIER
                            || current == Material.END_PORTAL_FRAME || current == Material.END_PORTAL
                            || current == Material.NETHER_PORTAL) {
                        continue;
                    }
                    if (dy >= 0) {
                        block.setType(Material.AIR, false);
                    } else {
                        Material material = rnd.nextDouble() < 0.45D
                                ? ores.get(rnd.nextInt(ores.size())) : Material.STONE;
                        block.setType(material, false);
                    }
                }
            }
        }
        Location effect = center.clone().add(0.5D, 1D, 0.5D);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, effect, 1);
        world.spawnParticle(Particle.FLAME, effect, 60, radius * 0.6D, 0.6D, radius * 0.6D, 0.02D);
        world.playSound(effect, Sound.ENTITY_GENERIC_EXPLODE, 1.0F, 0.8F);
        plugin.msg().send(sender, "events.meteorite.triggered", "x", x, "y", centerY, "z", z);
        if (plugin.cfg().main().bool("events.meteorite.broadcast", true)) {
            plugin.msg().broadcast("events.meteorite.broadcast", "x", x, "y", centerY, "z", z,
                    "world", world.getName());
        }
        return true;
    }

    // -------------------------------------------------------------- invasion

    public boolean startInvasion(CommandSender sender) {
        if (!invasionMobs.isEmpty()) {
            plugin.msg().send(sender, "events.invasion.active");
            return false;
        }
        if (Bukkit.getWorlds().isEmpty()) {
            plugin.msg().send(sender, "events.invasion.failed");
            return false;
        }
        World world = Bukkit.getWorlds().get(0);
        Location spawn = world.getSpawnLocation().clone();
        int count = Math.max(1, Math.min(100, plugin.cfg().main().integer("events.invasion.mobs", 12)));
        List<EntityType> types = new ArrayList<>();
        for (String raw : plugin.cfg().main().strings("events.invasion.types",
                List.of("ZOMBIE", "SKELETON", "SPIDER", "CREEPER"))) {
            try {
                EntityType type = EntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
                if (type.isSpawnable() && type.isAlive()) {
                    types.add(type);
                }
            } catch (IllegalArgumentException ignored) {
                // Type invalide ignore.
            }
        }
        if (types.isEmpty()) {
            types.add(EntityType.ZOMBIE);
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = rnd.nextDouble(0D, Math.PI * 2D);
            double dist = rnd.nextDouble(6D, 19D);
            int x = spawn.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = spawn.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            int y = world.getHighestBlockYAt(x, z) + 1;
            Location place = new Location(world, x + 0.5D, y, z + 0.5D);
            if (!world.getWorldBorder().isInside(place)) {
                continue;
            }
            try {
                Entity entity = world.spawnEntity(place, types.get(rnd.nextInt(types.size())));
                if (entity instanceof LivingEntity living) {
                    living.addScoreboardTag(INVASION_TAG);
                    invasionMobs.add(living.getUniqueId());
                    spawned++;
                } else {
                    entity.remove();
                }
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Monstre d'invasion non apparu : " + e.getMessage());
            }
        }
        if (spawned == 0) {
            plugin.msg().send(sender, "events.invasion.failed");
            return false;
        }
        int seconds = Math.max(10, plugin.cfg().main().integer("events.invasion.duration-seconds", 300));
        invasionEndsAt = System.currentTimeMillis() + seconds * 1000L;
        if (invasionTask != null) {
            invasionTask.cancel();
        }
        invasionTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (invasionMobs.isEmpty()) {
                return;
            }
            // Retire les monstres disparus sans mourir (despawn, /kill, explosion...).
            invasionMobs.removeIf(uuid -> {
                Entity entity = Bukkit.getEntity(uuid);
                return entity == null || !entity.isValid() || entity.isDead();
            });
            if (invasionMobs.isEmpty()) {
                finishInvasion(true);
                return;
            }
            if (System.currentTimeMillis() >= invasionEndsAt) {
                finishInvasion(false);
            }
        }, 20L, 20L);
        plugin.msg().broadcast("events.invasion.start", "count", spawned,
                "x", spawn.getBlockX(), "z", spawn.getBlockZ());
        return true;
    }

    public void stopInvasion(CommandSender sender) {
        if (invasionMobs.isEmpty()) {
            plugin.msg().send(sender, "events.invasion.none");
            return;
        }
        finishInvasion(false);
    }

    public void status(CommandSender sender) {
        String state = invasionMobs.isEmpty() ? "&cdesactivee" : "&aactive";
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&cInvasion : " + state
                + " &8| &7Monstres restants : &f" + invasionMobs.size());
    }

    private void finishInvasion(boolean cleared) {
        if (invasionTask != null) {
            invasionTask.cancel();
            invasionTask = null;
        }
        for (UUID uuid : new ArrayList<>(invasionMobs)) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) {
                entity.remove();
            }
        }
        invasionMobs.clear();
        invasionEndsAt = 0L;
        plugin.msg().broadcast(cleared ? "events.invasion.cleared" : "events.invasion.ended");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        if (!event.getEntity().getScoreboardTags().contains(INVASION_TAG)) {
            return;
        }
        invasionMobs.remove(event.getEntity().getUniqueId());
        Player killer = event.getEntity().getKiller();
        int reward = Math.max(0, plugin.cfg().main().integer("events.invasion.shard-per-kill", 2));
        if (killer != null && reward > 0) {
            ShardsModule shards = plugin.modules().get("shards", ShardsModule.class);
            if (shards != null) {
                long gain = shards.add(killer.getUniqueId(), reward);
                if (gain > 0) {
                    plugin.msg().send(killer, "events.invasion.kill-reward",
                            "amount", gain, "left", invasionMobs.size());
                }
            }
        }
        if (invasionMobs.isEmpty()) {
            finishInvasion(true);
        }
    }
}
