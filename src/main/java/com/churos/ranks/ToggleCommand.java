package com.churos.ranks;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/** /tab et /scoreboard : bascule personnelle des deux affichages. */
public final class ToggleCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final TabList tab;
    private final Sidebar sidebar;

    public ToggleCommand(ChurosSMP plugin, TabList tab, Sidebar sidebar) {
        this.plugin = plugin;
        this.tab = tab;
        this.sidebar = sidebar;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (command.getName().equalsIgnoreCase("tab")) {
            if (!player.hasPermission("churos.tab")) {
                plugin.msg().send(player, "general.no-permission");
                return true;
            }
            boolean enabled = tab.toggle(player);
            plugin.msg().send(player, enabled ? "tab.enabled" : "tab.disabled");
            return true;
        }
        if (!player.hasPermission("churos.scoreboard")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        boolean enabled = sidebar.toggle(player);
        plugin.msg().send(player, enabled ? "scoreboard.enabled" : "scoreboard.disabled");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
