package com.churos.economy.command;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import com.churos.economy.gui.BaltopGui;
import com.churos.model.Account;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/** /baltop [nombre] */
public final class BaltopCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public BaltopCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.economy.baltop")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        int limit = 20;
        if (args.length > 0) {
            try {
                limit = Math.max(1, Math.min(50, Integer.parseInt(args[0])));
            } catch (NumberFormatException ignored) {
                plugin.msg().send(sender, "economy.invalid-amount");
                return true;
            }
        }
        if (sender instanceof Player player) {
            new BaltopGui(plugin, player).open();
            return true;
        }
        List<Account> top = plugin.economy().top("balance", limit);
        plugin.msg().sendRaw(sender, "&8— &6Classement des plus riches &8—");
        int rank = 1;
        for (Account account : top) {
            plugin.msg().sendRaw(sender, "&e#" + rank + " &f" + account.name + " &8- &a" + Text.money(account.balance));
            rank++;
        }
        return true;
    }
}
