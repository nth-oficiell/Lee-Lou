package com.nthcore.economy.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /argent <add|delete|set|reset|check> <joueur> [montant] */
public final class ArgentCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("add", "delete", "set", "reset", "check");

    private final NTHCore plugin;

    public ArgentCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nthcore.economy.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length < 2) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/argent <add|delete|set|reset|check> <joueur> [montant]");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        UUID target = Players.find(plugin, args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return true;
        }
        plugin.accounts().get(target, args[1]);
        String name = Players.name(plugin, target);
        if (sub.equals("check") || sub.equals("voir")) {
            plugin.msg().send(sender, "economy.admin.check", "player", name,
                    "balance", Text.money(plugin.economy().balance(target)),
                    "bank", Text.money(plugin.economy().bank(target)));
            return true;
        }
        if (sub.equals("reset") || sub.equals("reinitialiser")) {
            plugin.economy().set(target, 0L);
            plugin.msg().send(sender, "economy.admin.reset", "player", name);
            log(sender, target, "RESET", 0L, "Reinitialisation par " + sender.getName());
            return true;
        }
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/argent <add|delete|set> <joueur> <montant>");
            return true;
        }
        long cents;
        try {
            cents = Text.parseMoney(args[2]);
        } catch (NumberFormatException e) {
            plugin.msg().send(sender, "economy.invalid-amount");
            return true;
        }
        if (cents < 0) {
            plugin.msg().send(sender, "economy.invalid-amount");
            return true;
        }
        switch (sub) {
            case "add", "ajouter", "give" -> {
                plugin.economy().refund(target, cents);
                plugin.msg().send(sender, "economy.admin.added",
                        "player", name, "amount", Text.money(cents),
                        "balance", Text.money(plugin.economy().balance(target)));
                log(sender, target, "ADD", cents, "Ajout par " + sender.getName());
            }
            case "delete", "remove", "retirer", "del" -> {
                long before = plugin.economy().balance(target);
                long removed = Math.min(before, cents);
                plugin.economy().set(target, before - removed);
                plugin.msg().send(sender, "economy.admin.removed",
                        "player", name, "amount", Text.money(removed),
                        "balance", Text.money(plugin.economy().balance(target)));
                log(sender, target, "REMOVE", -removed, "Retrait par " + sender.getName());
            }
            case "set", "definir" -> {
                plugin.economy().set(target, cents);
                plugin.msg().send(sender, "economy.admin.set",
                        "player", name, "amount", Text.money(cents));
                log(sender, target, "SET", cents, "Definition par " + sender.getName());
            }
            default -> plugin.msg().send(sender, "general.usage", "usage",
                    "/argent <add|delete|set|reset|check> <joueur> [montant]");
        }
        Fx.success(sender instanceof Player player ? player : null);
        return true;
    }

    private void log(CommandSender sender, UUID target, String type, long amount, String detail) {
        plugin.economy().log(target, type, amount, detail);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("nthcore.economy.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(SUBS, args[0]);
        }
        if (args.length == 2) {
            return filter(plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        if (args.length == 3) {
            return filter(List.of("1000000", "10000000", "100000000"), args[2]);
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
