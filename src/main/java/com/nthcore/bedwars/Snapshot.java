package com.nthcore.bedwars;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Copie profonde de l'etat d'un joueur avant la partie. */
public record Snapshot(ItemStack[] contents, ItemStack[] armor, ItemStack offhand,
                       int level, float exp, Location location, GameMode gameMode,
                       boolean allowFlight, boolean flying, double health, int food) {

    public static Snapshot of(Player player) {
        return new Snapshot(
                copy(player.getInventory().getContents()),
                copy(player.getInventory().getArmorContents()),
                copy(player.getInventory().getItemInOffHand()),
                player.getLevel(), player.getExp(), player.getLocation().clone(),
                player.getGameMode(), player.getAllowFlight(), player.isFlying(),
                player.getHealth(), player.getFoodLevel());
    }

    public static ItemStack[] copy(ItemStack[] source) {
        if (source == null) {
            return new ItemStack[0];
        }
        ItemStack[] out = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            out[i] = source[i] == null ? null : source[i].clone();
        }
        return out;
    }

    public static ItemStack copy(ItemStack source) {
        return source == null ? null : source.clone();
    }
}
