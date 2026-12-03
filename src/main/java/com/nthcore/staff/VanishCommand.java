package com.nthcore.staff;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /vanish : invisible pour les joueurs qui n'ont pas la permission de voir. */
public final class VanishCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final VanishService vanish;

    public VanishCommand(NTHCore plugin, VanishService vanish) {
        this.plugin = plugin;
        this.vanish = vanish;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.msg().send(sender, "general.players-only");
                return true;
            }
            if (!player.hasPermission("nthcore.vanish")) {
                plugin.msg().send(player, "general.no-permission");
                return true;
            }
            vanish.toggle(player);
            return true;
        }
        if (!sender.hasPermission("nthcore.vanish.other")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(sender, "general.target-offline");
            return true;
        }
        vanish.toggle(target);
        plugin.msg().send(sender, "vanish.other", "player", target.getName());
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !sender.hasPermission("nthcore.vanish.other")) {
            return List.of();
        }
        return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT)))
                .toList();
    }
}
