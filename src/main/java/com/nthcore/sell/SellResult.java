package com.nthcore.sell;

import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Resultat d'une vente : argent gagne, objets vendus et objets rendus. */
public record SellResult(long earned, int items, long orderEarned, long tax, List<ItemStack> returned) {
}
