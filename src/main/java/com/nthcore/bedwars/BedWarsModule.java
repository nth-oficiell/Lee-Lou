package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

/** Module BedWars : arene unique et parties automatiques. */
public final class BedWarsModule implements Module {

    private final NTHCore plugin;
    private Arena arena;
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
        MapGenerator.load(plugin);
        this.arena = Arena.load(plugin);
        // Première installation : la map se construit toute seule au démarrage.
        if (!arena.complete() && plugin.cfg().get("bedwars").bool("generator.enabled", true)) {
            plugin.getLogger().info("Aucune arène BedWars : génération automatique de la map...");
            String error = MapGenerator.generate(plugin, arena);
            if (error == null) {
                arena.save();
                plugin.getLogger().info("Arène BedWars générée et configurée automatiquement.");
            } else {
                plugin.getLogger().warning("Génération automatique impossible : " + error);
            }
        }
        this.game = new BedWarsGame(plugin, arena);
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
        return game.stateName() + ", " + game.playerCount() + " joueur(s)";
    }

    public Arena arena() {
        return arena;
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

    /** Construit la carte et sauvegarde la configuration de l'arène. */
    public boolean generate(CommandSender sender) {
        if (game != null && game.playerCount() > 0) {
            plugin.msg().send(sender, "bw.generate-busy");
            return false;
        }
        plugin.msg().send(sender, "bw.generating");
        String error = MapGenerator.generate(plugin, arena);
        if (error != null) {
            plugin.msg().send(sender, "bw.generate-failed", "reason", error);
            return false;
        }
        arena.save();
        plugin.msg().send(sender, "bw.generated");
        return true;
    }
}
