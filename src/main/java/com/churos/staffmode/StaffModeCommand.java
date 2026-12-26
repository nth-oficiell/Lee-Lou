package com.churos.staffmode;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/** /staffmode : bascule le mode staff du joueur. */
public final class StaffModeCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final StaffModeModule module;

    public StaffModeCommand(ChurosSMP plugin, StaffModeModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.staffmode")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        module.toggle(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
