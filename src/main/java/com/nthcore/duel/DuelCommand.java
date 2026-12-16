package com.nthcore.duel;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /duel : defier, accepter, refuser, abandonner et configurer l'arene. */
public final class DuelCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("accept", "deny", "leave", "info", "setarena");

    private final NTHCore plugin;
    private final DuelModule module;

    public DuelCommand(NTHCore plugin, DuelModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.duel") && !player.hasPermission("nthcore.duel.admin")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            module.info(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "accept" -> module.accept(player, args.length > 1 ? args[1] : null);
            case "deny", "refuse" -> module.deny(player, args.length > 1 ? args[1] : null);
            case "leave", "quitter" -> module.leave(player);
            case "info" -> module.info(player);
            case "setarena" -> setArena(player, args);
            default -> {
                long wager = 0L;
                if (args.length >= 2) {
                    try {
                        wager = com.nthcore.core.Text.parseMoney(args[1]);
                    } catch (NumberFormatException e) {
                        plugin.msg().send(player, "economy.invalid-amount");
                        return true;
                    }
                    if (wager < 0) {
                        plugin.msg().send(player, "economy.invalid-amount");
                        return true;
                    }
                }
                module.request(player, args[0], wager);
            }
        }
        return true;
    }

    private void setArena(Player player, String[] args) {
        if (!player.hasPermission("nthcore.duel.admin")) {
            plugin.msg().send(player, "general.no-permission");
            return;
        }
        if (args.length < 2 || !(args[1].equals("1") || args[1].equals("2"))) {
            plugin.msg().send(player, "general.usage", "usage", "/duel setarena <1|2>");
            return;
        }
        module.setArena(player, args[1]);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player)) {
            return List.of();
        }
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix) && (!sub.equals("setarena") || player.hasPermission("nthcore.duel.admin"))) {
                    out.add(sub);
                }
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!online.equals(player)
                        && online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(online.getName());
                }
            }
            return out;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("setarena")) {
                return List.of("1", "2");
            }
            if (!SUBCOMMANDS.contains(sub)) {
                return List.of("1000000", "10000000", "100000000");
            }
            if (sub.equals("accept") || sub.equals("deny") || sub.equals("refuse")) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                return Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                        .toList();
            }
        }
        return List.of();
    }
}
