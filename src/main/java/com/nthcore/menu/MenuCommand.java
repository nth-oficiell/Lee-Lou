package com.nthcore.menu;

import com.nthcore.NTHCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /menu */
public final class MenuCommand implements CommandExecutor {

    private final NTHCore plugin;

    public MenuCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.menu")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        new MenuGui(plugin, player).open();
        return true;
    }
}
