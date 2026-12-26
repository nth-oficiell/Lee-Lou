package com.churos.staff;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /staffmenu : menu unique des outils staff. */
public final class StaffMenuCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public StaffMenuCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.staffmenu")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        new StaffMenuGui(plugin, player).open();
        return true;
    }
}
