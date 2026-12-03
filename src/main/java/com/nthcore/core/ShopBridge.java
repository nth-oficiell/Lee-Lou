package com.nthcore.core;

import org.bukkit.Material;

/** Contrat expose par le module boutique aux autres modules. */
public interface ShopBridge {

    boolean isBuyable(Material material);

    boolean isSellable(Material material);

    /** Prix d'achat unitaire en centimes, 0 si indisponible. */
    long buyUnit(Material material);

    /** Prix de vente unitaire en centimes, 0 si non revendable. */
    long sellUnit(Material material);
}
