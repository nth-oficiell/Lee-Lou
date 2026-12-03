package com.nthcore.crates;

import org.bukkit.Material;

/** Une recompense de caisse, avec son poids de tirage. */
public record CrateReward(Material material, int amount, int weight, String name) {

    public boolean valid() {
        return material != null && !material.isAir() && amount > 0 && weight > 0;
    }
}
