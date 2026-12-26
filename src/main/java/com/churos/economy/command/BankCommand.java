package com.churos.economy.command;

import com.churos.ChurosSMP;
import com.churos.economy.gui.BankGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /bank */
public final class BankCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public BankCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.economy.bank")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        new BankGui(plugin, player).open();
        return true;
    }
}
