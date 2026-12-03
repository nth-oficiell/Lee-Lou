package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;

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
        this.arena = Arena.load(plugin);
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
}
