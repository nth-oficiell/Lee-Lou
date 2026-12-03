package com.nthcore.duel;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

/**
 * Etat d'un joueur avant un duel. Les inventaires sont copies en profondeur
 * pour pouvoir les restaurer a l'identique, sans jamais perdre ni dupliquer
 * un objet.
 */
record Snapshot(ItemStack[] contents, ItemStack[] armor, ItemStack offhand,
                int level, float exp, double health, int food,
                GameMode gameMode, boolean allowFlight, boolean flying,
                Location location) {

    static ItemStack[] copy(ItemStack[] items) {
        if (items == null) {
            return new ItemStack[0];
        }
        ItemStack[] copy = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            copy[i] = items[i] == null ? null : items[i].clone();
        }
        return copy;
    }

    static ItemStack copy(ItemStack item) {
        return item == null ? null : item.clone();
    }
}
