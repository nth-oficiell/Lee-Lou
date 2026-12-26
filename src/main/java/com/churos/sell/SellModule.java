package com.churos.sell;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import com.churos.sell.command.SellCommand;
import com.churos.sell.gui.SellGui;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

/** Module de vente rapide. */
public final class SellModule implements Module, Listener {

    private final ChurosSMP plugin;
    private SellService service;

    public SellModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "sell";
    }

    @Override
    public void enable() {
        this.service = new SellService(plugin);
        plugin.command("sell", new SellCommand(plugin, service));
    }

    @Override
    public void disable() {
    }

    public SellService service() {
        return service;
    }

    public void open(Player player) {
        new SellGui(plugin, service, player).open();
    }
}
