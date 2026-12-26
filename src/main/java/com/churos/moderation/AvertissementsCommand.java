package com.churos.moderation;

import com.churos.ChurosSMP;
import com.churos.core.Players;
import com.churos.moderation.gui.WarnsGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /avertissements [joueur] : GUI des warns avec suppression individuelle. */
public final class AvertissementsCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;

    public AvertissementsCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.mod.warn")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (args.length == 0) {
            new WarnsGui(plugin, player, null, null).open();
            return true;
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            plugin.msg().send(player, "general.player-not-found", "player", args[0]);
            return true;
        }
        String name = Players.name(plugin, target);
        new WarnsGui(plugin, player, target, name).open();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return org.bukkit.Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
