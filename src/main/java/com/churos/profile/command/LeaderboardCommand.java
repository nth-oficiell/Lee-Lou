package com.churos.profile.command;

import com.churos.ChurosSMP;
import com.churos.profile.ProfileModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /leaderboard [richesse|kills|temps|niveau] */
public final class LeaderboardCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final ProfileModule module;

    public LeaderboardCommand(ChurosSMP plugin, ProfileModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.leaderboard")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        module.openLeaderboard(player, args.length == 0 ? "richesse" : args[0].toLowerCase(Locale.ROOT));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("richesse", "kills", "temps", "niveau").stream()
                    .filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
