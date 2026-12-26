package com.churos.bedwars;

import com.churos.ChurosSMP;
import com.churos.core.Conf;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Arene BedWars : lobby, zone de jeu, equipes, lits et generateurs. */
public final class Arena {

    private final ChurosSMP plugin;
    private final Conf conf;
    private final String root;
    private Location lobby;
    private Location spectator;
    private Location pos1;
    private Location pos2;
    private final Map<TeamColor, Location> spawns = new EnumMap<>(TeamColor.class);
    private final Map<TeamColor, Location> beds = new EnumMap<>(TeamColor.class);
    private final Map<TeamColor, Map<Material, Location>> teamGenerators = new EnumMap<>(TeamColor.class);
    private final Map<Material, Location> midGenerators = new EnumMap<>(Material.class);

    public Arena(ChurosSMP plugin, Conf conf, String root) {
        this.plugin = plugin;
        this.conf = conf;
        this.root = root == null ? "" : root;
        for (TeamColor team : TeamColor.values()) {
            teamGenerators.put(team, new EnumMap<>(Material.class));
        }
    }

    public static Arena load(ChurosSMP plugin) {
        return load(plugin, plugin.cfg().get("bedwars"), "");
    }

    public static Arena load(ChurosSMP plugin, Conf conf, String root) {
        Arena arena = new Arena(plugin, conf, root);
        arena.lobby = readLocation(conf, arena.path("arena.lobby"));
        arena.spectator = readLocation(conf, arena.path("arena.spectator"));
        arena.pos1 = readLocation(conf, arena.path("arena.pos1"));
        arena.pos2 = readLocation(conf, arena.path("arena.pos2"));
        for (TeamColor team : TeamColor.values()) {
            arena.spawns.put(team, readLocation(conf, arena.path("teams." + team.name() + ".spawn")));
            arena.beds.put(team, readLocation(conf, arena.path("teams." + team.name() + ".bed")));
            arena.teamGenerators.get(team).put(Material.IRON_INGOT,
                    readLocation(conf, arena.path("generators." + team.name() + ".iron")));
            arena.teamGenerators.get(team).put(Material.GOLD_INGOT,
                    readLocation(conf, arena.path("generators." + team.name() + ".gold")));
        }
        arena.midGenerators.put(Material.DIAMOND,
                readLocation(conf, arena.path("generators.diamond")));
        arena.midGenerators.put(Material.EMERALD,
                readLocation(conf, arena.path("generators.emerald")));
        return arena;
    }

    private String path(String path) {
        return root.isBlank() ? path : root + "." + path;
    }

    public String root() {
        return root;
    }

    public void save() {
        writeLocation(conf, path("arena.lobby"), lobby);
        writeLocation(conf, path("arena.spectator"), spectator);
        writeLocation(conf, path("arena.pos1"), pos1);
        writeLocation(conf, path("arena.pos2"), pos2);
        for (TeamColor team : TeamColor.values()) {
            writeLocation(conf, path("teams." + team.name() + ".spawn"), spawns.get(team));
            writeLocation(conf, path("teams." + team.name() + ".bed"), beds.get(team));
            for (Map.Entry<Material, Location> entry : teamGenerators.get(team).entrySet()) {
                String key = entry.getKey() == Material.IRON_INGOT ? "iron" : "gold";
                writeLocation(conf, path("generators." + team.name() + "." + key), entry.getValue());
            }
        }
        writeLocation(conf, path("generators.diamond"), midGenerators.get(Material.DIAMOND));
        writeLocation(conf, path("generators.emerald"), midGenerators.get(Material.EMERALD));
        conf.save();
    }

    public boolean complete() {
        return missing().isEmpty();
    }

    /** Elements manquants, pour /bw info et /bw save. */
    public List<String> missing() {
        List<String> missing = new ArrayList<>();
        if (lobby == null || lobby.getWorld() == null) {
            missing.add("lobby");
        }
        if (spectator == null || spectator.getWorld() == null) {
            missing.add("spectateur");
        }
        if (pos1 == null || pos2 == null) {
            missing.add("zone pos1/pos2");
        } else if (pos1.getWorld() == null || pos2.getWorld() == null) {
            missing.add("monde de la zone");
        } else if (!pos1.getWorld().equals(pos2.getWorld())) {
            missing.add("pos1/pos2 dans le meme monde");
        }
        for (TeamColor team : TeamColor.values()) {
            Location spawn = spawns.get(team);
            if (spawn == null || spawn.getWorld() == null) {
                missing.add("spawn " + team.name());
            }
            Location bed = beds.get(team);
            if (bed == null || bed.getWorld() == null) {
                missing.add("lit " + team.name());
            } else if (!hasBedNear(bed)) {
                missing.add("lit " + team.name() + " introuvable");
            }
        }
        return missing;
    }

    private boolean hasBedNear(Location center) {
        if (center.getWorld() == null) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Material material = center.getWorld().getBlockAt(
                            center.getBlockX() + dx, center.getBlockY() + dy, center.getBlockZ() + dz).getType();
                    if (material.name().endsWith("_BED")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public boolean inside(Location location) {
        if (location == null || pos1 == null || pos2 == null
                || location.getWorld() == null || pos1.getWorld() == null) {
            return false;
        }
        if (!location.getWorld().equals(pos1.getWorld())) {
            return false;
        }
        int minX = Math.min(pos1.getBlockX(), pos2.getBlockX());
        int minY = Math.min(pos1.getBlockY(), pos2.getBlockY());
        int minZ = Math.min(pos1.getBlockZ(), pos2.getBlockZ());
        int maxX = Math.max(pos1.getBlockX(), pos2.getBlockX());
        int maxY = Math.max(pos1.getBlockY(), pos2.getBlockY());
        int maxZ = Math.max(pos1.getBlockZ(), pos2.getBlockZ());
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public World world() {
        return pos1 == null ? null : pos1.getWorld();
    }

    public Location lobby() {
        return lobby;
    }

    public void lobby(Location lobby) {
        this.lobby = lobby == null ? null : lobby.clone();
    }

    public Location spectator() {
        return spectator;
    }

    public void spectator(Location spectator) {
        this.spectator = spectator == null ? null : spectator.clone();
    }

    public Location pos1() {
        return pos1;
    }

    public void pos1(Location pos1) {
        this.pos1 = pos1 == null ? null : pos1.toBlockLocation();
    }

    public Location pos2() {
        return pos2;
    }

    public void pos2(Location pos2) {
        this.pos2 = pos2 == null ? null : pos2.toBlockLocation();
    }

    public Location spawn(TeamColor team) {
        return spawns.get(team);
    }

    public void spawn(TeamColor team, Location location) {
        spawns.put(team, location == null ? null : location.clone());
    }

    public Location bed(TeamColor team) {
        return beds.get(team);
    }

    public void bed(TeamColor team, Location location) {
        beds.put(team, location == null ? null : location.toBlockLocation());
    }

    public Location teamGenerator(TeamColor team, Material resource) {
        return teamGenerators.get(team).get(resource);
    }

    public void teamGenerator(TeamColor team, Material resource, Location location) {
        teamGenerators.get(team).put(resource, location == null ? null : location.clone());
    }

    public Location midGenerator(Material resource) {
        return midGenerators.get(resource);
    }

    public void midGenerator(Material resource, Location location) {
        midGenerators.put(resource, location == null ? null : location.clone());
    }

    private static Location readLocation(Conf conf, String path) {
        String worldName = conf.str(path + ".world", "");
        if (worldName.isBlank()) {
            return null;
        }
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world,
                conf.dec(path + ".x", 0D),
                conf.dec(path + ".y", 64D),
                conf.dec(path + ".z", 0D),
                (float) conf.dec(path + ".yaw", 0D),
                (float) conf.dec(path + ".pitch", 0D));
    }

    private static void writeLocation(Conf conf, String path, Location location) {
        if (location == null || location.getWorld() == null) {
            conf.raw().set(path + ".world", "");
            return;
        }
        conf.raw().set(path + ".world", location.getWorld().getName());
        conf.raw().set(path + ".x", location.getX());
        conf.raw().set(path + ".y", location.getY());
        conf.raw().set(path + ".z", location.getZ());
        conf.raw().set(path + ".yaw", (double) location.getYaw());
        conf.raw().set(path + ".pitch", (double) location.getPitch());
    }
}
