package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/** Module BedWars : deux arènes générées, vote et parties automatiques. */
public final class BedWarsModule implements Module {

    private final NTHCore plugin;
    private Arena arena;
    private Arena secondary;
    private String primaryWorld;
    private String secondaryWorld;
    private int primaryX;
    private int primaryZ;
    private int secondaryX;
    private int secondaryZ;
    private List<Arena> arenas = List.of();
    private BedWarsGame game;

    public BedWarsModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "bedwars";
    }

    @Override
    public void enable() {
        Conf conf = plugin.cfg().get("bedwars");
        primaryWorld = conf.str("generator.world", "nthcore_bedwars").trim();
        primaryX = conf.integer("generator.center-x", 0);
        primaryZ = conf.integer("generator.center-z", 0);
        secondaryWorld = conf.str("generator.second-world", "nthcore_bedwars_2").trim();
        secondaryX = conf.integer("generator.second-center-x", 0);
        secondaryZ = conf.integer("generator.second-center-z", 0);

        MapGenerator.load(plugin, primaryWorld);
        this.arena = Arena.load(plugin, conf, "");
        List<Arena> loaded = new ArrayList<>();
        loaded.add(arena);

        if (!secondaryWorld.isBlank() && !secondaryWorld.equalsIgnoreCase(primaryWorld)) {
            MapGenerator.load(plugin, secondaryWorld);
            this.secondary = Arena.load(plugin, conf, "arena2");
            loaded.add(secondary);
        }
        this.arenas = List.copyOf(loaded);

        // Première installation : les maps se construisent toutes seules.
        if (conf.bool("generator.enabled", true)) {
            if (!arena.complete()) {
                plugin.getLogger().info("Aucune arène BedWars : génération automatique de la map 1...");
                generateOne(arena, primaryWorld, primaryX, primaryZ);
            }
            if (secondary != null && !secondary.complete()) {
                plugin.getLogger().info("Génération automatique de la map BedWars 2...");
                generateOne(secondary, secondaryWorld, secondaryX, secondaryZ);
            }
        }

        this.game = new BedWarsGame(plugin, arena, arenas);
        BedWarsCustomItems customItems = new BedWarsCustomItems(plugin, game);
        Bukkit.getPluginManager().registerEvents(customItems, plugin);
        game.setCustomItems(customItems);
        Bukkit.getPluginManager().registerEvents(game, plugin);
        plugin.command("bw", new BedWarsCommand(plugin, this));
    }

    @Override
    public void disable() {
        if (game != null) {
            game.shutdown();
        }
    }

    @Override
    public String status() {
        if (game == null) {
            return "inactif";
        }
        return game.stateName() + ", " + game.playerCount() + " joueur(s), "
                + arenas.size() + " arène(s)";
    }

    public Arena arena() {
        return game == null ? arena : game.arena();
    }

    public Arena secondaryArena() {
        return secondary;
    }

    public int arenaCount() {
        return arenas.size();
    }

    public BedWarsGame game() {
        return game;
    }

    /**
     * Garantit qu'une arène existe : la génère automatiquement au premier
     * /bw join ou /bw start si elle n'a jamais été configurée.
     */
    public boolean ensureArena(CommandSender sender) {
        if (arena.complete()) {
            return true;
        }
        if (!plugin.cfg().get("bedwars").bool("generator.enabled", true)) {
            plugin.msg().send(sender, "bw.no-arena");
            return false;
        }
        return generate(sender);
    }

    /** Construit les cartes et sauvegarde la configuration des arènes. */
    public boolean generate(CommandSender sender) {
        if (game != null && game.playerCount() > 0) {
            plugin.msg().send(sender, "bw.generate-busy");
            return false;
        }
        plugin.msg().send(sender, "bw.generating");
        String first = generateOne(arena, primaryWorld, primaryX, primaryZ);
        if (first != null) {
            plugin.msg().send(sender, "bw.generate-failed", "reason", first);
            return false;
        }
        if (secondary != null) {
            String second = generateOne(secondary, secondaryWorld, secondaryX, secondaryZ);
            if (second != null) {
                plugin.msg().send(sender, "bw.generate-failed", "reason", second);
                return false;
            }
        }
        plugin.msg().send(sender, "bw.generated");
        return true;
    }

    private String generateOne(Arena target, String world, int centerX, int centerZ) {
        String error = MapGenerator.generate(plugin, target, world, centerX, centerZ);
        if (error == null) {
            target.save();
        }
        return error;
    }
}
