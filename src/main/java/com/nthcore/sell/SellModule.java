package com.nthcore.sell;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import com.nthcore.sell.command.SellCommand;
import com.nthcore.sell.gui.SellGui;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

/** Module de vente rapide. */
public final class SellModule implements Module, Listener {

    private final NTHCore plugin;
    private SellService service;

    public SellModule(NTHCore plugin) {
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
