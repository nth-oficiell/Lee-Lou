package com.nthcore.bedwars;

import org.bukkit.Location;
import org.bukkit.Material;

/** Un generateur d'une ressource, avec son compteur de ticks. */
public final class Generator {

    private final Location location;
    private final Material resource;
    private final int intervalTicks;
    private int counter;

    public Generator(Location location, Material resource, int intervalTicks) {
        this.location = location;
        this.resource = resource;
        this.intervalTicks = Math.max(20, intervalTicks);
    }

    public Location location() {
        return location;
    }

    public Material resource() {
        return resource;
    }

    /** Retourne true quand un item doit etre lache (toutes les 20 ticks). */
    public boolean tick() {
        counter += 20;
        if (counter < intervalTicks) {
            return false;
        }
        counter = 0;
        return true;
    }
}
