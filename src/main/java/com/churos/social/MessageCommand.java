package com.churos.social;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /msg (mp) et /reply (r) : messages prives avec dernier correspondant. */
public final class MessageCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final SocialModule module;

    public MessageCommand(ChurosSMP plugin, SocialModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.msg")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (command.getName().equalsIgnoreCase("reply")) {
            return reply(player, args);
        }
        if (args.length < 2) {
            plugin.msg().send(player, "general.usage", "usage", "/msg <joueur> <message>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(player, "msg.offline", "player", args[0]);
            return true;
        }
        if (target.equals(player)) {
            plugin.msg().send(player, "msg.self");
            return true;
        }
        String message = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        if (message.isEmpty()) {
            plugin.msg().send(player, "general.usage", "usage", "/msg <joueur> <message>");
            return true;
        }
        send(player, target, message);
        return true;
    }

    private boolean reply(Player player, String[] args) {
        if (args.length == 0) {
            plugin.msg().send(player, "general.usage", "usage", "/reply <message>");
            return true;
        }
        UUID targetId = module.lastMessage().get(player.getUniqueId());
        Player target = targetId == null ? null : Bukkit.getPlayer(targetId);
        if (target == null) {
            plugin.msg().send(player, "msg.no-reply");
            return true;
        }
        String message = String.join(" ", args).trim();
        if (message.isEmpty()) {
            plugin.msg().send(player, "general.usage", "usage", "/reply <message>");
            return true;
        }
        send(player, target, message);
        return true;
    }

    private void send(Player from, Player to, String message) {
        try {
            if (module.ignores().ignores(to.getUniqueId(), from.getUniqueId())) {
                plugin.msg().send(from, "msg.ignored", "player", to.getName());
                return;
            }
        } catch (RuntimeException e) {
            plugin.msg().send(from, "general.database-error");
            return;
        }
        module.lastMessage().put(from.getUniqueId(), to.getUniqueId());
        module.lastMessage().put(to.getUniqueId(), from.getUniqueId());
        plugin.msg().send(from, "msg.sent", "player", to.getName(), "message", message);
        plugin.msg().send(to, "msg.received", "player", from.getName(), "message", message);
        com.churos.core.Fx.click(to);
        com.churos.core.Fx.play(to, org.bukkit.Sound.BLOCK_NOTE_BLOCK_PLING, 0.8F, 1.4F);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || command.getName().equalsIgnoreCase("reply")) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
