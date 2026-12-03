package com.nthcore.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.UUID;

/** Un home enregistre. */
public record Home(int id, UUID owner, String name, String world, double x, double y, double z,
                   float yaw, float pitch, String icon) {

    public Location toLocation() {
        World bukkitWorld = Bukkit.getWorld(world);
        if (bukkitWorld == null) {
            return null;
        }
        return new Location(bukkitWorld, x, y, z, yaw, pitch);
    }

    public Material iconMaterial() {
        Material material = Material.matchMaterial(icon == null ? "" : icon);
        return material == null ? Material.RED_BED : material;
    }

    public String prettyCoords() {
        return (int) Math.floor(x) + ", " + (int) Math.floor(y) + ", " + (int) Math.floor(z);
    }
}
