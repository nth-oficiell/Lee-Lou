package com.nthcore.economy.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import com.nthcore.economy.gui.BalanceGui;
import com.nthcore.model.Account;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** /balance [joueur] */
public final class BalanceCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;

    public BalanceCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        UUID target;
        if (args.length > 0) {
            if (!sender.hasPermission("nthcore.economy.balance.others")) {
                plugin.msg().send(sender, "general.no-permission");
                return true;
            }
            target = Players.find(plugin, args[0]);
            if (target == null) {
                plugin.msg().send(sender, "general.player-not-found", "player", args[0]);
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player.getUniqueId();
        } else {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }

        String name = Players.name(plugin, target);
        if (sender instanceof Player player) {
            new BalanceGui(plugin, player, target, name).open();
        } else {
            Account account = plugin.accounts().get(target);
            plugin.msg().sendRaw(sender, "&8— &bSolde de &f" + name + " &8—");
            plugin.msg().sendRaw(sender, "&7Especes : &a" + Text.money(account.balance));
            plugin.msg().sendRaw(sender, "&7Banque : &6" + Text.money(account.bank));
            plugin.msg().sendRaw(sender, "&7Total : &e" + Text.money(account.balance + account.bank));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("nthcore.economy.balance.others")) {
            return plugin.getServer().getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }
}
