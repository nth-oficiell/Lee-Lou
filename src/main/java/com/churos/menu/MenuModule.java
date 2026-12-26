package com.churos.menu;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import com.churos.gui.Gui;
import org.bukkit.entity.Player;

/** Module menu : point d'entree unique vers toutes les fonctionnalites. */
public final class MenuModule implements Module {

    private final ChurosSMP plugin;

    public MenuModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "menu";
    }

    @Override
    public void enable() {
        plugin.command("menu", new MenuCommand(plugin));
        plugin.guis().menuFactory(this::mainMenu);
    }

    @Override
    public void disable() {
    }

    public Gui mainMenu(Player player) {
        return new MenuGui(plugin, player);
    }
}
