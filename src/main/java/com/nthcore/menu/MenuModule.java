package com.nthcore.menu;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import com.nthcore.gui.Gui;
import org.bukkit.entity.Player;

/** Module menu : point d'entree unique vers toutes les fonctionnalites. */
public final class MenuModule implements Module {

    private final NTHCore plugin;

    public MenuModule(NTHCore plugin) {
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
