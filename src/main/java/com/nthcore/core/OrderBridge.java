package com.nthcore.core;

import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Contrat expose par le module commandes aux autres modules. */
public interface OrderBridge {

    /**
     * Remplit les meilleures commandes ouvertes avec les objets du vendeur.
     * Le vendeur est paye immediatement. Retourne la quantite reellement absorbee.
     */
    int fillOrders(Player seller, Material material, int amount);

    /**
     * Remplit uniquement les commandes dont le prix unitaire net (apres taxe
     * commande) est strictement superieur a minNetUnitPrice.
     */
    int fillOrdersAtLeastNet(Player seller, Material material, int amount, long minNetUnitPrice);

    /** Meilleur prix unitaire en centimes propose par une commande, 0 si aucune. */
    long bestUnitPrice(Material material);
}
