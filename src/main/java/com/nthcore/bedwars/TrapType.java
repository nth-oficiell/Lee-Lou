package com.nthcore.bedwars;

import org.bukkit.Material;

/** Pièges achetables qui se déclenchent quand un ennemi entre dans une base. */
public enum TrapType {

    ALARM("Alerte", Material.BELL, Material.GOLD_INGOT, 5,
            "Prévient toute l'équipe qu'un ennemi est dans la base."),
    SLOW("Ralentissement", Material.COBWEB, Material.EMERALD, 2,
            "Ralentit fortement l'ennemi qui entre."),
    BLIND("Cécité", Material.INK_SAC, Material.EMERALD, 3,
            "Rend l'ennemi aveugle quelques secondes."),
    COUNTER("Contre-attaque", Material.IRON_SWORD, Material.DIAMOND, 2,
            "Blesse et affaiblit l'ennemi qui entre.");

    private final String label;
    private final Material icon;
    private final Material currency;
    private final int cost;
    private final String description;

    TrapType(String label, Material icon, Material currency, int cost, String description) {
        this.label = label;
        this.icon = icon;
        this.currency = currency;
        this.cost = cost;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public Material icon() {
        return icon;
    }

    public Material currency() {
        return currency;
    }

    public int cost() {
        return cost;
    }

    public String description() {
        return description;
    }
}
