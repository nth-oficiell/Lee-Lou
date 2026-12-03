package com.nthcore.sell;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Module;
import com.nthcore.core.OrderBridge;
import com.nthcore.core.ShopBridge;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Vente unifiee : les commandes /orders sont remplies en priorite si elles
 * rapportent plus que le prix boutique, le reste part a la boutique.
 * Les objets non vendables sont retournes a l'appelant.
 */
public final class SellService {

    private final NTHCore plugin;

    public SellService(NTHCore plugin) {
        this.plugin = plugin;
    }

    private ShopBridge shop() {
        Module module = plugin.modules().get("shop");
        return module instanceof ShopBridge bridge ? bridge : null;
    }

    private com.nthcore.shop.ShopModule shopModule() {
        Module module = plugin.modules().get("shop");
        return module instanceof com.nthcore.shop.ShopModule shopModule ? shopModule : null;
    }

    /** Valeur exacte payee par la boutique pour une quantite donnee. */
    public long shopValue(Material material, int amount) {
        com.nthcore.shop.ShopModule shop = shopModule();
        if (shop != null) {
            return shop.sellValue(material, amount);
        }
        ShopBridge bridge = shop();
        return bridge == null ? 0L : bridge.sellUnit(material) * Math.max(0, amount);
    }

    private long orderValue(Material material, int amount) {
        if (!ordersPriority()) {
            return 0L;
        }
        OrderBridge orders = orders();
        if (orders == null) {
            return 0L;
        }
        try {
            return orders.bestUnitPrice(material) * Math.max(0, amount);
        } catch (RuntimeException ignored) {
            return 0L;
        }
    }

    private OrderBridge orders() {
        Module module = plugin.modules().get("orders");
        return module instanceof OrderBridge bridge ? bridge : null;
    }

    public boolean ordersPriority() {
        return plugin.cfg().shop().bool("settings.orders-priority", true);
    }

    public double sellTaxPercent() {
        return Math.max(0D, plugin.cfg().shop().dec("settings.sell-tax-percent", 2D));
    }

    /** Meilleur prix unitaire disponible pour ce materiau (commandes incluses). */
    public long bestUnit(Material material) {
        if (material == null) {
            return 0L;
        }
        long unit = Math.max(0L, shopValue(material, 1));
        long bestOrder = Math.max(0L, orderValue(material, 1));
        return Math.max(unit, bestOrder);
    }

    public boolean canSell(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || Items.isMenuItem(stack)) {
            return false;
        }
        int amount = Math.max(1, stack.getAmount());
        return Math.max(shopValue(stack.getType(), amount), orderValue(stack.getType(), amount)) > 0;
    }

    /** Estimation du montant rapporte par une pile, sans effet de bord. */
    public long estimate(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || Items.isMenuItem(stack)) {
            return 0L;
        }
        int amount = Math.max(1, stack.getAmount());
        return Math.max(shopValue(stack.getType(), amount), orderValue(stack.getType(), amount));
    }

    /**
     * Vend les piles fournies. Les objets sont consideres comme deja retires de
     * l'inventaire du joueur. L'argent est verse immediatement.
     */
    public SellResult sell(Player player, List<ItemStack> stacks) {
        UUID uuid = player.getUniqueId();
        long earned = 0L;
        long orderEarned = 0L;
        long taxTotal = 0L;
        int sold = 0;
        List<ItemStack> returned = new ArrayList<>();

        OrderBridge orders = orders();
        boolean priority = ordersPriority();
        double taxPercent = sellTaxPercent();

        for (ItemStack stack : stacks) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            if (Items.isMenuItem(stack)) {
                returned.add(stack.clone());
                continue;
            }
            Material material = stack.getType();
            int amount = stack.getAmount();
            int filled = 0;

            boolean useOrders = orders != null && priority && amount > 0
                    && orderValue(material, amount) > shopValue(material, amount);
            if (useOrders) {
                long before = plugin.economy().balance(uuid);
                try {
                    filled = orders.fillOrders(player, material, amount);
                    filled = Math.max(0, Math.min(amount, filled));
                    long gain = Math.max(0L, plugin.economy().balance(uuid) - before);
                    earned += gain;
                    orderEarned += gain;
                } catch (RuntimeException e) {
                    plugin.getLogger().warning("Remplissage de commande impossible pour "
                            + material.name() + " : " + e.getMessage());
                    returned.add(stack.clone());
                    continue;
                }
            }

            int remaining = amount - filled;
            long shopGross = shopValue(material, remaining);
            if (remaining > 0 && shopGross > 0) {
                long gross = shopGross;
                long tax = plugin.economy().taxPercent(gross, taxPercent);
                long net = Math.max(0L, gross - tax);
                if (net > 0) {
                    plugin.economy().deposit(uuid, net);
                }
                earned += net;
                taxTotal += tax;
                sold += remaining;
            } else if (remaining > 0) {
                ItemStack back = stack.clone();
                back.setAmount(remaining);
                returned.add(back);
            }
            sold += filled;
        }

        if (earned > 0) {
            try {
                plugin.economy().log(uuid, "VENTE", earned, sold + " objet(s) vendu(s)");
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Journal de vente indisponible : " + e.getMessage());
            }
        }
        return new SellResult(earned, sold, orderEarned, taxTotal, returned);
    }
}
