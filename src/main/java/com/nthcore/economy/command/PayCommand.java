package com.nthcore.economy.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** /pay <joueur> <montant> */
public final class PayCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;

    public PayCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.economy.pay")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length < 2) {
            plugin.msg().send(player, "general.usage", "usage", "/pay <joueur> <montant>");
            return true;
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            plugin.msg().send(player, "general.player-not-found", "player", args[0]);
            return true;
        }
        if (target.equals(player.getUniqueId())) {
            plugin.msg().send(player, "economy.pay.self");
            return true;
        }
        long cents;
        try {
            cents = Text.parseMoney(args[1]);
        } catch (NumberFormatException e) {
            plugin.msg().send(player, "economy.invalid-amount");
            return true;
        }
        if (cents <= 0) {
            plugin.msg().send(player, "economy.invalid-amount");
            return true;
        }
        if (!plugin.economy().has(player.getUniqueId(), cents)) {
            plugin.msg().send(player, "economy.not-enough", "amount", Text.money(cents),
                    "balance", Text.money(plugin.economy().balance(player.getUniqueId())));
            return true;
        }
        long threshold = plugin.cfg().economy().money("pay.confirm-threshold", "1000000");
        if (cents >= threshold) {
            plugin.msg().send(player, "economy.pay.confirm",
                    "amount", Text.money(cents), "player", Players.name(plugin, target));
            plugin.input().ask(player, "Tape 'confirmer' pour valider le paiement.", input -> {
                if (input.equalsIgnoreCase("confirmer") || input.equalsIgnoreCase("oui")) {
                    execute(player, target, cents);
                } else {
                    plugin.msg().send(player, "general.cancelled");
                }
            });
            return true;
        }
        execute(player, target, cents);
        return true;
    }

    private void execute(Player sender, UUID target, long cents) {
        if (!plugin.economy().has(sender.getUniqueId(), cents)) {
            plugin.msg().send(sender, "economy.not-enough", "amount", Text.money(cents),
                    "balance", Text.money(plugin.economy().balance(sender.getUniqueId())));
            Fx.error(sender);
            return;
        }
        long tax = plugin.economy().payTax(sender.getUniqueId(), cents);
        long received = Math.max(0L, cents - tax);
        if (!plugin.economy().transfer(sender.getUniqueId(), target, cents)) {
            plugin.msg().send(sender, "economy.not-enough", "amount", Text.money(cents),
                    "balance", Text.money(plugin.economy().balance(sender.getUniqueId())));
            Fx.error(sender);
            return;
        }
        // La taxe est prelevee sur le montant recu : l'argent quitte bien l'economie.
        if (tax > 0) {
            plugin.economy().withdraw(target, Math.min(tax, received));
            plugin.economy().log(sender.getUniqueId(), "TAXE", -tax, "Taxe sur /pay");
        }
        plugin.economy().log(sender.getUniqueId(), "PAY", -cents, "Paiement a " + Players.name(plugin, target));
        plugin.economy().log(target, "PAY", received, "Paiement de " + sender.getName());

        String targetName = Players.name(plugin, target);
        plugin.msg().send(sender, "economy.pay.sent", "amount", Text.money(received), "player", targetName,
                "tax", Text.money(tax));
        Fx.money(sender);
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            plugin.msg().send(online, "economy.pay.received", "amount", Text.money(received), "player", sender.getName());
            Fx.money(online);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return plugin.getServer().getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[0].toLowerCase()))
                    .filter(name -> !name.equalsIgnoreCase(sender.getName())).toList();
        }
        return List.of();
    }
}
