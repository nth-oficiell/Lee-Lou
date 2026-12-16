package com.nthcore.kits;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Définition d'un kit chargée depuis kits.yml. */
public record KitDef(String id, String name, Material icon, int slot, String permission, String role,
                     long cooldownMillis, List<String> description, List<ItemStack> items) {
}
