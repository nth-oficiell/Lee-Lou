package com.churos.bedwars;

import com.churos.ChurosSMP;
import com.churos.core.Conf;
import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bed;

import java.util.Locale;

/**
 * Génère une arène BedWars complète dans un monde dédié, puis renseigne
 * l'{@link Arena} : lobby, spectateurs, zone, quatre îles, lits et générateurs.
 *
 * <p>Le monde est volontairement plat et vide autour de la structure. La
 * génération est synchrone (elle doit l'être pour Bukkit) et ne s'exécute
 * qu'à la demande : /bw generate ou premier /bw join.</p>
 */
public final class MapGenerator {

    private static final int TEAM_RADIUS = 11;
    private static final int CENTER_RADIUS = 14;
    private static final int LOBBY_RADIUS = 8;
    private static final int CLEAR_RADIUS = 70;

    private MapGenerator() {
    }

    /**
     * Recharge le monde BedWars s'il existe déjà sur le disque. Paper stocke
     * les mondes créés à chaud dans une dimension et ne les recharge pas tout
     * seul : sans cet appel, l'arène paraîtrait vide après un redémarrage.
     * Ne crée rien si aucune donnée n'existe (le premier /bw join génère).
     */
    public static World load(ChurosSMP plugin) {
        Conf conf = plugin.cfg().get("bedwars");
        return load(plugin, conf.str("generator.world", "churos_bedwars"));
    }

    public static World load(ChurosSMP plugin, String worldName) {
        Conf conf = plugin.cfg().get("bedwars");
        if (worldName == null) {
            return null;
        }
        worldName = worldName.trim();
        if (worldName.isEmpty() || !worldName.matches("[A-Za-z0-9_-]{1,40}")) {
            return null;
        }
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            return world;
        }
        if (!conf.bool("generator.enabled", true)) {
            return null;
        }
        try {
            // Charge la dimension existante si elle est sur le disque ; sinon
            // crée un monde plat vide que /bw generate remplira.
            world = new WorldCreator(worldName)
                    .type(WorldType.FLAT)
                    .generateStructures(false)
                    .createWorld();
            if (world != null) {
                plugin.getLogger().info("Monde BedWars prêt : " + worldName);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Impossible de charger le monde BedWars " + worldName
                    + " : " + e.getClass().getSimpleName());
        }
        return world;
    }

    /**
     * Construit la carte et configure l'arène.
     *
     * @return {@code null} en cas de succès, sinon un message d'erreur court.
     */
    public static String generate(ChurosSMP plugin, Arena arena) {
        Conf conf = plugin.cfg().get("bedwars");
        return generate(plugin, arena, conf.str("generator.world", "churos_bedwars").trim(),
                conf.integer("generator.center-x", 0), conf.integer("generator.center-z", 0));
    }

    public static String generate(ChurosSMP plugin, Arena arena, String worldName,
                                  int centerX, int centerZ) {
        Conf conf = plugin.cfg().get("bedwars");
        if (worldName == null || worldName.isBlank()) {
            worldName = "churos_bedwars";
        }
        worldName = worldName.trim();
        if (!worldName.matches("[A-Za-z0-9_-]{1,40}")) {
            return "nom de monde invalide";
        }
        if (worldName.equalsIgnoreCase("world")
                || worldName.equalsIgnoreCase("world_nether")
                || worldName.equalsIgnoreCase("world_the_end")) {
            return "choisis un monde dédié, pas le monde principal";
        }

        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            WorldCreator creator = new WorldCreator(worldName)
                    .environment(World.Environment.NORMAL)
                    .type(WorldType.FLAT)
                    .generateStructures(false);
            world = creator.createWorld();
        }
        if (world == null) {
            return "impossible de créer le monde " + worldName;
        }
        if (!world.getPlayers().isEmpty()) {
            return "le monde " + worldName + " contient déjà des joueurs";
        }

        int baseY = conf.integer("generator.base-y", 64);
        int lobbyY = conf.integer("generator.lobby-y", 100);
        int distance = Math.max(32, conf.integer("generator.team-distance", 46));

        try {
            prepareWorld(world, centerX, centerZ, baseY, lobbyY);
            clearArea(world, centerX - CLEAR_RADIUS, baseY - 12, centerZ - CLEAR_RADIUS,
                    centerX + CLEAR_RADIUS, baseY + 18, centerZ + CLEAR_RADIUS);
            clearArea(world, centerX - LOBBY_RADIUS - 4, lobbyY - 2, centerZ - LOBBY_RADIUS - 4,
                    centerX + LOBBY_RADIUS + 4, lobbyY + 8, centerZ + LOBBY_RADIUS + 4);

            buildLobby(world, centerX, centerZ, lobbyY);
            buildCenter(world, centerX, centerZ, baseY);

            for (TeamColor team : TeamColor.values()) {
                int x = centerX + teamX(team, distance);
                int z = centerZ + teamZ(team, distance);
                buildTeamIsland(world, arena, team, x, z, baseY, centerX, centerZ);
            }

            setDiamond(world, arena, centerX, centerZ, baseY);
            setEmerald(world, arena, centerX, centerZ, baseY);

            arena.lobby(new Location(world, centerX + 0.5D, lobbyY + 1D, centerZ + 0.5D, 0F, 0F));
            arena.spectator(new Location(world, centerX + 0.5D, lobbyY + 1D, centerZ + 3.5D, 180F, 0F));
            arena.pos1(new Location(world, centerX - CLEAR_RADIUS + 5, baseY - 12, centerZ - CLEAR_RADIUS + 5));
            arena.pos2(new Location(world, centerX + CLEAR_RADIUS - 5, baseY + 18, centerZ + CLEAR_RADIUS - 5));

            world.setSpawnLocation(centerX, lobbyY + 1, centerZ);
            world.save();
            return null;
        } catch (Exception e) {
            plugin.getLogger().warning("Generation BedWars impossible : " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " - " + e.getMessage()));
            return "erreur pendant la construction (" + e.getClass().getSimpleName() + ")";
        }
    }

    private static int teamX(TeamColor team, int distance) {
        return switch (team) {
            case BLUE -> distance;
            case YELLOW -> -distance;
            default -> 0;
        };
    }

    private static int teamZ(TeamColor team, int distance) {
        return switch (team) {
            case RED -> -distance;
            case GREEN -> distance;
            default -> 0;
        };
    }

    private static void prepareWorld(World world, int centerX, int centerZ, int baseY, int lobbyY) {
        world.setAutoSave(true);
        world.setDifficulty(Difficulty.PEACEFUL);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(6000L);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.DO_FIRE_TICK, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, false);
        world.setGameRule(GameRule.ANNOUNCE_ADVANCEMENTS, false);
        world.setGameRule(GameRule.SHOW_DEATH_MESSAGES, true);
        world.getWorldBorder().setCenter(centerX, centerZ);
        world.getWorldBorder().setSize(180D);
        // Charge les chunks autour de la future structure avant de les vider.
        for (int x = centerX - LOBBY_RADIUS - 4; x <= centerX + LOBBY_RADIUS + 4; x += 16) {
            for (int z = centerZ - LOBBY_RADIUS - 4; z <= centerZ + LOBBY_RADIUS + 4; z += 16) {
                world.getChunkAt(x >> 4, z >> 4).load();
            }
        }
    }

    private static void clearArea(World world, int minX, int minY, int minZ,
                                  int maxX, int maxY, int maxZ) {
        int fromY = Math.max(world.getMinHeight(), minY);
        int toY = Math.min(world.getMaxHeight() - 1, maxY);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = fromY; y <= toY; y++) {
                    world.getBlockAt(x, y, z).setType(Material.AIR, false);
                }
            }
        }
    }

    private static void buildLobby(World world, int centerX, int centerZ, int y) {
        disc(world, centerX, y - 1, centerZ, LOBBY_RADIUS, Material.STONE);
        disc(world, centerX, y, centerZ, LOBBY_RADIUS, Material.SMOOTH_QUARTZ);
        ring(world, centerX, y, centerZ, LOBBY_RADIUS, Material.LIGHT_BLUE_STAINED_GLASS);
        // Barrière invisible : les joueurs en attente ne tombent pas du lobby.
        for (int height = 1; height <= 2; height++) {
            ring(world, centerX, y + height, centerZ, LOBBY_RADIUS, Material.BARRIER);
        }
        set(world, centerX, y, centerZ, Material.SEA_LANTERN);
    }

    private static void buildCenter(World world, int centerX, int centerZ, int y) {
        disc(world, centerX, y - 1, centerZ, CENTER_RADIUS, Material.STONE);
        disc(world, centerX, y, centerZ, CENTER_RADIUS, Material.SMOOTH_QUARTZ);
        ring(world, centerX, y, centerZ, CENTER_RADIUS, Material.CYAN_TERRACOTTA);
        for (int dx = -8; dx <= 8; dx += 4) {
            for (int dz = -8; dz <= 8; dz += 4) {
                if (dx * dx + dz * dz <= 64) {
                    set(world, centerX + dx, y + 1, centerZ + dz, Material.QUARTZ_PILLAR);
                }
            }
        }
        set(world, centerX, y, centerZ, Material.SEA_LANTERN);
        set(world, centerX, y, centerZ + 6, Material.SEA_LANTERN);
    }

    private static void buildTeamIsland(World world, Arena arena, TeamColor team,
                                        int x, int z, int y, int centerX, int centerZ) {
        disc(world, x, y - 1, z, TEAM_RADIUS, Material.STONE);
        disc(world, x, y, z, TEAM_RADIUS, Material.GRASS_BLOCK);
        ring(world, x, y, z, TEAM_RADIUS, team.wool());
        ring(world, x, y, z, TEAM_RADIUS - 2, team.wool());

        Location bed = new Location(world, x, y + 1, z);
        setBed(world, x, y + 1, z, team);

        int towardX = Integer.signum(centerX - x);
        int towardZ = Integer.signum(centerZ - z);
        float yaw = switch (team) {
            case RED -> 0F;
            case BLUE -> 90F;
            case GREEN -> 180F;
            case YELLOW -> 270F;
        };
        Location spawn = new Location(world,
                x + towardX * 5 + 0.5D, y + 1D, z + towardZ * 5 + 0.5D, yaw, 0F);

        Location iron = new Location(world, x + 4.5D, y + 1D, z + 4.5D);
        Location gold = new Location(world, x - 4.5D, y + 1D, z - 4.5D);
        set(world, x + 4, y, z + 4, Material.IRON_BLOCK);
        set(world, x - 4, y, z - 4, Material.GOLD_BLOCK);
        set(world, x, y + 1, z - 4, Material.TORCH);

        arena.spawn(team, spawn);
        arena.bed(team, bed);
        arena.teamGenerator(team, Material.IRON_INGOT, iron);
        arena.teamGenerator(team, Material.GOLD_INGOT, gold);
    }

    private static void setDiamond(World world, Arena arena, int centerX, int centerZ, int y) {
        set(world, centerX, y, centerZ - 6, Material.DIAMOND_BLOCK);
        arena.midGenerator(Material.DIAMOND,
                new Location(world, centerX + 0.5D, y + 1D, centerZ - 5.5D));
    }

    private static void setEmerald(World world, Arena arena, int centerX, int centerZ, int y) {
        set(world, centerX, y, centerZ + 6, Material.EMERALD_BLOCK);
        arena.midGenerator(Material.EMERALD,
                new Location(world, centerX + 0.5D, y + 1D, centerZ + 6.5D));
    }

    private static void setBed(World world, int x, int y, int z, TeamColor team) {
        Material material;
        try {
            material = Material.valueOf(team.name().toUpperCase(Locale.ROOT) + "_BED");
        } catch (IllegalArgumentException e) {
            material = Material.RED_BED;
        }
        Bed foot = (Bed) material.createBlockData();
        foot.setFacing(BlockFace.SOUTH);
        foot.setPart(Bed.Part.FOOT);
        world.getBlockAt(x, y, z).setBlockData(foot, false);

        Bed head = (Bed) material.createBlockData();
        head.setFacing(BlockFace.SOUTH);
        head.setPart(Bed.Part.HEAD);
        world.getBlockAt(x, y, z + 1).setBlockData(head, false);
    }

    private static void disc(World world, int centerX, int y, int centerZ, int radius, Material material) {
        int radiusSquared = radius * radius;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radiusSquared) {
                    set(world, centerX + dx, y, centerZ + dz, material);
                }
            }
        }
    }

    private static void ring(World world, int centerX, int y, int centerZ, int radius, Material material) {
        int inner = Math.max(0, radius - 1);
        int outerSquared = radius * radius;
        int innerSquared = inner * inner;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int distance = dx * dx + dz * dz;
                if (distance <= outerSquared && distance >= innerSquared) {
                    set(world, centerX + dx, y, centerZ + dz, material);
                }
            }
        }
    }

    private static void set(World world, int x, int y, int z, Material material) {
        world.getBlockAt(x, y, z).setType(material, false);
    }
}
