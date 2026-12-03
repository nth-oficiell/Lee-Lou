package com.nthcore.shop;

import org.bukkit.Material;

import java.util.List;

/** Un article vendu dans la boutique. Prix en centimes pour un lot de {@code amount}. */
public record ShopItem(String category, Material material, String name, int amount, long buy, long sell,
                       List<String> lore) {

    /** Prix d'achat unitaire arrondi. */
    public long buyUnit() {
        return amount <= 0 ? buy : Math.round((double) buy / amount);
    }

    /** Prix de vente unitaire arrondi. */
    public long sellUnit() {
        return amount <= 0 ? sell : Math.round((double) sell / amount);
    }
}
