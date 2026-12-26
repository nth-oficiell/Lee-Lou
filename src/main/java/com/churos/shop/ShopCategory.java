package com.churos.shop;

import org.bukkit.Material;

import java.util.List;

/** Une categorie de la boutique. */
public record ShopCategory(String id, String name, Material icon, int slot, List<String> description,
                           List<ShopItem> items) {
}
