package com.nthcore.sell.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.sell.SellResult;
import com.nthcore.sell.SellService;
import com.nthcore.sell.gui.SellGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /sell [all|hand] */
public final class SellCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final SellService service;

    public SellCommand(NTHCore plugin, SellService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.sell.use")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            new SellGui(plugin, service, player).open();
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "all" -> {
                if (!player.hasPermission("nthcore.sell.all")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                sellAll(player);
            }
            case "hand" -> {
                if (!player.hasPermission("nthcore.sell.hand")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                sellHand(player);
            }
            case "gui", "menu" -> new SellGui(plugin, service, player).open();
            default -> plugin.msg().send(player, "general.usage", "usage", "/sell [all|hand]");
        }
        return true;
    }

    private void sellAll(Player player) {
        Inventory inventory = player.getInventory();
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType().isAir() || Items.isMenuItem(stack)) {
                continue;
            }
            if (!service.canSell(stack)) {
                continue;
            }
            stacks.add(stack.clone());
            inventory.setItem(slot, null);
        }
        if (stacks.isEmpty()) {
            plugin.msg().send(player, "sell.no-eligible");
            Fx.error(player);
            return;
        }
        SellResult result;
        try {
            result = service.sell(player, stacks);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Vente impossible : " + e.getMessage());
            Items.give(player, stacks);
            plugin.msg().send(player, "general.database-error");
            return;
        }
        Items.give(player, result.returned());
        if (result.items() <= 0) {
            plugin.msg().send(player, "sell.no-eligible");
            Fx.error(player);
            return;
        }
        plugin.msg().send(player, "sell.all-sold",
                "items", result.items(),
                "amount", Text.money(result.earned()));
        if (result.orderEarned() > 0) {
            plugin.msg().send(player, "sell.order-bonus", "amount", Text.money(result.orderEarned()));
        }
        if (result.tax() > 0) {
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&8Taxe de vente : &7" + Text.money(result.tax()));
        }
        Fx.money(player);
    }

    private void sellHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) {
            plugin.msg().send(player, "sell.hand-empty");
            Fx.error(player);
            return;
        }
        if (!service.canSell(hand)) {
            plugin.msg().send(player, "shop.not-sellable");
            Fx.error(player);
            return;
        }
        ItemStack sold = hand.clone();
        player.getInventory().setItemInMainHand(null);
        SellResult result;
        try {
            result = service.sell(player, List.of(sold));
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Vente impossible : " + e.getMessage());
            player.getInventory().setItemInMainHand(sold);
            plugin.msg().send(player, "general.database-error");
            return;
        }
        Items.give(player, result.returned());
        if (result.items() <= 0) {
            plugin.msg().send(player, "sell.no-eligible");
            Fx.error(player);
            return;
        }
        plugin.msg().send(player, "sell.all-sold",
                "items", result.items(),
                "amount", Text.money(result.earned()));
        if (result.orderEarned() > 0) {
            plugin.msg().send(player, "sell.order-bonus", "amount", Text.money(result.orderEarned()));
        }
        if (result.tax() > 0) {
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&8Taxe de vente : &7" + Text.money(result.tax()));
        }
        Fx.money(player);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("all", "hand").stream().filter(option -> option.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
