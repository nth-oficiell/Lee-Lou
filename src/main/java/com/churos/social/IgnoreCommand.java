package com.churos.social;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /ignore : masque le chat d'un joueur et bloque ses messages prives. */
public final class IgnoreCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final SocialModule module;

    public IgnoreCommand(ChurosSMP plugin, SocialModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.ignore")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            list(player);
            return true;
        }
        Player online = Bukkit.getPlayerExact(args[0]);
        OfflinePlayer target = online;
        if (target == null) {
            target = Bukkit.getOfflinePlayer(args[0]);
            if (!target.hasPlayedBefore() && !target.isOnline()) {
                plugin.msg().send(player, "general.player-not-found", "player", args[0]);
                return true;
            }
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            plugin.msg().send(player, "ignore.self");
            return true;
        }
        String name = target.getName() == null ? args[0] : target.getName();
        try {
            if (module.ignores().toggle(player.getUniqueId(), target.getUniqueId())) {
                plugin.msg().send(player, "ignore.added", "player", name);
            } else {
                plugin.msg().send(player, "ignore.removed", "player", name);
            }
        } catch (RuntimeException e) {
            plugin.msg().send(player, "general.database-error");
        }
        return true;
    }

    private void list(Player player) {
        try {
            List<UUID> ignored = module.ignores().list(player.getUniqueId());
            plugin.msg().send(player, "ignore.list-header", "count", ignored.size());
            if (ignored.isEmpty()) {
                plugin.msg().send(player, "ignore.list-empty");
                return;
            }
            for (UUID uuid : ignored) {
                OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
                String name = offline.getName() == null ? uuid.toString().substring(0, 8) : offline.getName();
                plugin.msg().send(player, "ignore.list-entry", "player", name);
            }
        } catch (RuntimeException e) {
            plugin.msg().send(player, "general.database-error");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
