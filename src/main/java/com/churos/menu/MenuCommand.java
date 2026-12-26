package com.churos.menu;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /menu */
public final class MenuCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public MenuCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.menu")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        new MenuGui(plugin, player).open();
        return true;
    }
}
