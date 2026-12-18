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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Vente unifiee : les commandes /orders sont remplies en priorite si elles
 * rapportent net plus que le prix boutique, le reste part a la boutique.
 * Les montants annonces sont nets de taxes, comme le paiement reel.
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

    /** Valeur brute payee par la boutique pour une quantite donnee. */
    public long shopValue(Material material, int amount) {
        com.nthcore.shop.ShopModule shop = shopModule();
        if (shop != null) {
            return shop.sellValue(material, amount);
        }
        ShopBridge bridge = shop();
        return bridge == null ? 0L : mul(bridge.sellUnit(material), Math.max(0, amount));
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

    public double orderTaxPercent() {
        return Math.max(0D, plugin.cfg().main().dec("orders.tax-percent", 2D));
    }

    private long netAfterTax(long gross, double percent) {
        long tax = plugin.economy().taxPercent(gross, percent);
        return Math.max(0L, gross - tax);
    }

    private static long mul(long a, long b) {
        if (a <= 0L || b <= 0L) {
            return 0L;
        }
        try {
            return Math.multiplyExact(a, b);
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
    }

    /** Montant net reellement verse par la boutique pour une quantite. */
    public long shopNet(Material material, int amount) {
        if (material == null || amount <= 0) {
            return 0L;
        }
        return netAfterTax(shopValue(material, amount), sellTaxPercent());
    }

    /** Montant net estime via la meilleure commande ouverte. */
    public long orderNet(Material material, int amount) {
        if (material == null || amount <= 0 || !ordersPriority()) {
            return 0L;
        }
        OrderBridge bridge = orders();
        if (bridge == null) {
            return 0L;
        }
        try {
            long unit = Math.max(0L, bridge.bestUnitPrice(material));
            return netAfterTax(mul(unit, amount), orderTaxPercent());
        } catch (RuntimeException ignored) {
            return 0L;
        }
    }

    /** Meilleur prix unitaire net disponible pour ce materiau (commandes incluses). */
    public long bestUnit(Material material) {
        if (material == null) {
            return 0L;
        }
        return Math.max(shopNet(material, 1), orderNet(material, 1));
    }

    public boolean canSell(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || Items.isMenuItem(stack)) {
            return false;
        }
        int amount = Math.max(1, stack.getAmount());
        return shopNet(stack.getType(), amount) > 0 || orderNet(stack.getType(), amount) > 0;
    }

    /** Estimation nette du montant rapporte par une pile, sans effet de bord. */
    public long estimate(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || Items.isMenuItem(stack)) {
            return 0L;
        }
        int amount = Math.max(1, stack.getAmount());
        return Math.max(shopNet(stack.getType(), amount), orderNet(stack.getType(), amount));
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
        Map<Material, Integer> shopSold = new LinkedHashMap<>();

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

            // Les commandes ne sont utilisees que si leur prix net depasse le
            // prix net de la boutique, pour ne jamais faire perdre au joueur.
            if (orders != null && priority && amount > 0) {
                long minOrderUnit = shopNet(material, amount) / amount;
                long before = plugin.economy().balance(uuid);
                try {
                    filled = orders.fillOrdersAtLeastNet(player, material, amount, minOrderUnit);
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
            if (remaining > 0) {
                long gross = shopValue(material, remaining);
                if (gross > 0) {
                    long tax = plugin.economy().taxPercent(gross, taxPercent);
                    long net = Math.max(0L, gross - tax);
                    if (net > 0) {
                        plugin.economy().deposit(uuid, net);
                    }
                    earned += net;
                    taxTotal += tax;
                    sold += remaining;
                    shopSold.merge(material, remaining, Integer::sum);
                } else {
                    ItemStack back = stack.clone();
                    back.setAmount(remaining);
                    returned.add(back);
                }
            }
            sold += filled;
        }

        // La pression est appliquee une seule fois, apres la transaction :
        // tous les objets vendus ensemble profitent du meme prix.
        com.nthcore.shop.ShopModule shopModule = shopModule();
        if (shopModule != null) {
            for (Map.Entry<Material, Integer> entry : shopSold.entrySet()) {
                shopModule.recordSell(entry.getKey(), entry.getValue());
            }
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
