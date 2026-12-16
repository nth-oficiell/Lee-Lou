package com.nthcore.shards;

import com.nthcore.NTHCore;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /shards : boutique de shards et administration. */
public final class ShardsCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("add", "remove", "set", "balance");

    private final NTHCore plugin;
    private final ShardsModule module;

    public ShardsCommand(NTHCore plugin, ShardsModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.msg().send(sender, "general.players-only");
                return true;
            }
            if (!player.hasPermission("nthcore.shards")) {
                plugin.msg().send(player, "general.no-permission");
                return true;
            }
            module.openShop(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (List.of("balance", "solde", "voir").contains(sub)) {
            UUID target;
            if (args.length >= 2) {
                target = Players.find(plugin, args[1]);
                if (target == null) {
                    plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
                    return true;
                }
            } else if (sender instanceof Player player) {
                target = player.getUniqueId();
            } else {
                plugin.msg().send(sender, "general.players-only");
                return true;
            }
            plugin.msg().send(sender, "shards.balance",
                    "player", Players.name(plugin, target),
                    "amount", Text.number(module.balance(target)));
            return true;
        }
        if (!sender.hasPermission("nthcore.shards.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage", "/shards <add|remove|set> <joueur> <nombre>");
            return true;
        }
        UUID target = Players.find(plugin, args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return true;
        }
        long amount;
        try {
            amount = Long.parseLong(args[2]);
        } catch (NumberFormatException e) {
            plugin.msg().send(sender, "general.invalid-number");
            return true;
        }
        if (amount < 0) {
            plugin.msg().send(sender, "general.invalid-number");
            return true;
        }
        String name = Players.name(plugin, target);
        switch (sub) {
            case "add", "ajouter", "give" -> {
                long gain = module.add(target, amount);
                plugin.msg().send(sender, "shards.admin-added",
                        "player", name, "amount", Text.number(gain),
                        "total", Text.number(module.balance(target)));
            }
            case "remove", "retirer", "del" -> {
                if (!module.remove(target, amount)) {
                    plugin.msg().send(sender, "shards.admin-too-low", "player", name);
                    return true;
                }
                plugin.msg().send(sender, "shards.admin-removed",
                        "player", name, "amount", Text.number(amount),
                        "total", Text.number(module.balance(target)));
            }
            case "set", "definir" -> {
                module.set(target, amount);
                plugin.msg().send(sender, "shards.admin-set",
                        "player", name, "amount", Text.number(amount));
            }
            default -> plugin.msg().send(sender, "general.usage", "usage",
                    "/shards <add|remove|set|balance> <joueur> <nombre>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBS, args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove")
                || args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("balance"))) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(value);
            }
        }
        return out;
    }
}
