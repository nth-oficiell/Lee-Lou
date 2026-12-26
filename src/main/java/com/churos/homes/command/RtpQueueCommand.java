package com.churos.homes.command;

import com.churos.ChurosSMP;
import com.churos.homes.HomesModule;
import com.churos.homes.RtpQueueService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/** /rtpqueue : file d'attente des teleportations aleatoires. */
public final class RtpQueueCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final RtpQueueService queue;

    public RtpQueueCommand(ChurosSMP plugin, HomesModule module) {
        this.plugin = plugin;
        this.queue = module.rtpQueue();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.rtp")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            queue.join(player);
            return true;
        }
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "leave", "quitter" -> queue.leave(player);
            case "status", "position" -> queue.status(player);
            default -> {
                queue.join(player);
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(java.util.Locale.ROOT);
        return List.of("leave", "status").stream()
                .filter(option -> option.startsWith(prefix))
                .toList();
    }
}
