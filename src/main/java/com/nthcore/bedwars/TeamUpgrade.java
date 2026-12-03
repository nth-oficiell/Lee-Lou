package com.nthcore.bedwars;

import org.bukkit.Material;

/** Améliorations permanentes d'équipe achetées pendant une partie. */
public enum TeamUpgrade {

    FORGE("Forge", Material.FURNACE, Material.IRON_INGOT, 8, 3,
            "Générateurs d'équipe plus rapides."),
    ARMOR("Armure", Material.LEATHER_CHESTPLATE, Material.GOLD_INGOT, 6, 3,
            "Protection supplémentaire pour toute l'équipe."),
    SWORD("Épée", Material.WOODEN_SWORD, Material.GOLD_INGOT, 5, 3,
            "Tranchant sur les épées de l'équipe."),
    PICKAXE("Pioche", Material.WOODEN_PICKAXE, Material.GOLD_INGOT, 5, 3,
            "Efficacité sur les pioches de l'équipe."),
    HEAL("Régénération", Material.GOLDEN_APPLE, Material.GOLD_INGOT, 10, 2,
            "Régénération près du spawn de l'équipe."),
    RESPAWN("Respawn", Material.CLOCK, Material.DIAMOND, 2, 2,
            "Réduit le temps de réapparition.");

    private final String label;
    private final Material icon;
    private final Material currency;
    private final int baseCost;
    private final int maxLevel;
    private final String description;

    TeamUpgrade(String label, Material icon, Material currency, int baseCost,
                int maxLevel, String description) {
        this.label = label;
        this.icon = icon;
        this.currency = currency;
        this.baseCost = baseCost;
        this.maxLevel = maxLevel;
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

    public int baseCost() {
        return baseCost;
    }

    public int maxLevel() {
        return maxLevel;
    }

    public String description() {
        return description;
    }

    public int cost(int currentLevel) {
        return baseCost * (Math.max(0, currentLevel) + 1);
    }
}
