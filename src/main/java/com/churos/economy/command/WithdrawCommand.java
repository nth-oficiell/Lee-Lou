package com.churos.economy.command;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /withdraw [montant] */
public final class WithdrawCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public WithdrawCommand(ChurosSMP plugin) {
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
        if (args.length == 0) {
            plugin.input().askMoney(player, "Montant a retirer ?", cents -> withdraw(player, cents),
                    input -> plugin.msg().send(player, "economy.invalid-amount"));
            return true;
        }
        try {
            withdraw(player, Text.parseMoney(args[0]));
        } catch (NumberFormatException e) {
            plugin.msg().send(player, "economy.invalid-amount");
        }
        return true;
    }

    private void withdraw(Player player, long cents) {
        if (plugin.economy().bankWithdraw(player.getUniqueId(), cents)) {
            Fx.money(player);
            plugin.msg().send(player, "economy.bank.withdrawn", "amount", Text.money(cents),
                    "balance", Text.money(plugin.economy().bank(player.getUniqueId())));
        } else {
            Fx.error(player);
            plugin.msg().send(player, "economy.bank.insufficient");
        }
    }
}
