package com.nthcore.staff;

import com.nthcore.NTHCore;
import com.nthcore.core.Players;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /invsee et /ecsee */
public final class StaffCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;

    public StaffCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player staff)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        boolean ender = command.getName().equalsIgnoreCase("ecsee");
        String permission = ender ? "nthcore.ecsee" : "nthcore.invsee";
        if (!staff.hasPermission(permission)) {
            plugin.msg().send(staff, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.msg().send(staff, "general.usage", "usage", "/" + command.getName() + " <joueur>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(staff, "general.target-offline");
            return true;
        }
        if (target.equals(staff) && !staff.hasPermission("nthcore.admin")) {
            plugin.msg().send(staff, "general.no-permission");
            return true;
        }
        new StaffContainerGui(plugin, staff, target, ender).open();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        return List.of();
    }
}
