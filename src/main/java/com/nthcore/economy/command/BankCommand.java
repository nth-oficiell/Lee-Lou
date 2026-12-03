package com.nthcore.economy.command;

import com.nthcore.NTHCore;
import com.nthcore.economy.gui.BankGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /bank */
public final class BankCommand implements CommandExecutor {

    private final NTHCore plugin;

    public BankCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.economy.bank")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        new BankGui(plugin, player).open();
        return true;
    }
}
