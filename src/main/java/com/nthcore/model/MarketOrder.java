package com.nthcore.model;

import org.bukkit.Material;

import java.util.UUID;

/** Commande d'achat d'un joueur (/orders). */
public record MarketOrder(long id, UUID owner, String ownerName, Material material, int amount,
                          int remaining, long unitPrice, long created) {

    public long totalValue() {
        return unitPrice * remaining;
    }
}
