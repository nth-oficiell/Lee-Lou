package com.churos.shop;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Items;
import com.churos.core.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Achats de la boutique : verifications, paiement et livraison sans perte. */
public final class ShopService {

    public static final int[] MULTIPLIERS = {1, 2, 4, 8};

    private final ChurosSMP plugin;
    private final PriceService prices;

    public ShopService(ChurosSMP plugin, PriceService prices) {
        this.plugin = plugin;
        this.prices = prices;
    }

    public long basePrice(ShopItem item, int multiplier) {
        return prices.buyPrice(item) * Math.max(1, multiplier);
    }

    public long tax(ShopItem item, int multiplier) {
        return plugin.economy().taxPercent(basePrice(item, multiplier), prices.buyTaxPercent());
    }

    public long total(ShopItem item, int multiplier) {
        return basePrice(item, multiplier) + tax(item, multiplier);
    }

    public long confirmThreshold() {
        return prices.confirmThreshold();
    }

    public int maxMultiplier(ShopItem item) {
        int maxByQuantity = prices.maxQuantity() / Math.max(1, item.amount());
        int best = 0;
        for (int multiplier : MULTIPLIERS) {
            if (multiplier <= maxByQuantity) {
                best = multiplier;
            }
        }
        return best;
    }

    /** Plus gros multiplicateur que le joueur peut payer (0 si aucun). */
    public int maxAffordableMultiplier(Player player, ShopItem item) {
        if (player == null || item == null) {
            return 0;
        }
        int best = 0;
        for (int multiplier : MULTIPLIERS) {
            if (multiplier <= maxMultiplier(item)
                    && plugin.economy().has(player.getUniqueId(), total(item, multiplier))) {
                best = multiplier;
            }
        }
        return best;
    }

    /** Tente un achat. Retourne true seulement si l'argent a ete debite et les objets donnes. */
    public boolean buy(Player player, ShopItem item, int multiplier) {
        return buy(player, item, multiplier, true);
    }

    /**
     * Achat avec option de silence : les achats rapides depuis le menu sont
     * confirmes en action bar pour ne pas noyer le chat quand on enchaine.
     */
    public boolean buy(Player player, ShopItem item, int multiplier, boolean announce) {
        if (player == null || item == null || multiplier <= 0) {
            return false;
        }
        int totalItems = item.amount() * multiplier;
        if (totalItems > prices.maxQuantity()) {
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cQuantite maximale : &f"
                    + prices.maxQuantity() + " &cobjets par achat.");
            Fx.error(player);
            return false;
        }
        if (item.buy() <= 0) {
            plugin.msg().send(player, "shop.not-buyable");
            Fx.error(player);
            return false;
        }
        long base = basePrice(item, multiplier);
        long tax = tax(item, multiplier);
        long total = base + tax;

        if (!plugin.economy().has(player.getUniqueId(), total)) {
            plugin.msg().send(player, "shop.no-money", "price", Text.money(total));
            Fx.error(player);
            return false;
        }
        if (!Items.hasSpace(player, new ItemStack(item.material()), totalItems)) {
            plugin.msg().send(player, "shop.no-space");
            Fx.error(player);
            return false;
        }
        if (!plugin.economy().withdraw(player.getUniqueId(), total)) {
            plugin.msg().send(player, "shop.no-money", "price", Text.money(total));
            Fx.error(player);
            return false;
        }

        give(player, item.material(), totalItems);
        prices.recordBuy(item, totalItems);
        plugin.economy().log(player.getUniqueId(), "ACHAT", -total,
                totalItems + "x " + item.material().name() + (tax > 0 ? " (taxe " + Text.money(tax) + ")" : ""));
        if (announce) {
            plugin.msg().send(player, "shop.buy.success",
                    "amount", totalItems,
                    "item", Text.plain(item.name()),
                    "price", Text.money(total));
            if (tax > 0) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&8Taxe incluse : &7" + Text.money(tax)
                        + " &8(base " + Text.money(base) + ")");
            }
        } else {
            Fx.actionBar(player, "&aAchat &f" + totalItems + "x " + Text.plain(item.name())
                    + " &7» &e-" + Text.money(total));
        }
        Fx.money(player);
        return true;
    }

    private void give(Player player, Material material, int amount) {
        int left = amount;
        int maxStack = Math.max(1, material.getMaxStackSize());
        while (left > 0) {
            int stack = Math.min(maxStack, left);
            Items.give(player, new ItemStack(material, stack));
            left -= stack;
        }
    }
}
