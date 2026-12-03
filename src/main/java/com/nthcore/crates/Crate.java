package com.nthcore.crates;

import org.bukkit.Material;

import java.util.List;

/** Definition immuable d'une caisse. */
public record Crate(String id, String name, Material icon, String keyName, Material block,
                    List<CrateReward> rewards) {

    public Crate {
        rewards = List.copyOf(rewards);
    }

    public boolean hasBlock() {
        return block != null && !block.isAir();
    }

    public int totalWeight() {
        int total = 0;
        for (CrateReward reward : rewards) {
            if (reward.valid()) {
                total += reward.weight();
            }
        }
        return total;
    }
}
