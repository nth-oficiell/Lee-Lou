package com.nthcore.orders.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Text;
import com.nthcore.orders.OrdersModule;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /orders [creer|mes|historique|rechercher] */
public final class OrdersCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final OrdersModule module;

    public OrdersCommand(NTHCore plugin, OrdersModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.orders.use")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            module.open(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "creer", "create", "new" -> {
                if (!player.hasPermission("nthcore.orders.create")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                startCreation(player);
            }
            case "mes", "mine", "own" -> module.openOwn(player);
            case "historique", "history" -> module.openHistory(player);
            case "rechercher", "search" -> {
                if (args.length >= 2) {
                    module.openSearch(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                } else {
                    plugin.input().ask(player, "Quel objet rechercher ?", input ->
                            module.openSearch(player, input));
                }
            }
            case "annuler", "cancel" -> {
                if (args.length < 2) {
                    plugin.msg().send(player, "general.usage", "usage", "/orders annuler <id>");
                    return true;
                }
                try {
                    long id = Long.parseLong(args[1]);
                    if (module.cancel(player, id)) {
                        Fx.success(player);
                    }
                } catch (NumberFormatException e) {
                    plugin.msg().send(player, "general.invalid-number");
                }
            }
            default -> plugin.msg().send(player, "general.usage",
                    "usage", "/orders [creer|mes|historique|rechercher]");
        }
        return true;
    }

    private void startCreation(Player player) {
        plugin.input().ask(player, "Quel objet veux-tu acheter ? (nom Minecraft, ex: DIAMOND)", itemName -> {
            Material material = Material.matchMaterial(itemName.trim().toUpperCase(Locale.ROOT)
                    .replace(' ', '_').replace('-', '_'));
            if (material == null || material.isAir() || !material.isItem()) {
                plugin.msg().send(player, "orders.create.invalid-item");
                Fx.error(player);
                return;
            }
            plugin.input().ask(player, "Quelle quantité veux-tu acheter ?", amountInput -> {
                int amount;
                try {
                    amount = Integer.parseInt(amountInput.trim());
                } catch (NumberFormatException e) {
                    plugin.msg().send(player, "general.invalid-number");
                    return;
                }
                plugin.input().ask(player, "Quel prix unitaire proposes-tu ?", priceInput -> {
                    long price;
                    try {
                        price = Text.parseMoney(priceInput);
                    } catch (NumberFormatException e) {
                        plugin.msg().send(player, "economy.invalid-amount");
                        return;
                    }
                    module.create(player, material, amount, price);
                });
            });
        });
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String option : List.of("creer", "mes", "historique", "rechercher", "annuler")) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("annuler")) {
            return List.of("<id>");
        }
        return List.of();
    }
}
