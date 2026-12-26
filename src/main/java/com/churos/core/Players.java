package com.churos.core;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Resolution de joueurs en ligne ou hors ligne. */
public final class Players {

    private Players() {
    }

    public static UUID find(ChurosSMP plugin, String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        UUID stored = plugin.accounts().findByName(name);
        if (stored != null) {
            return stored;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayerIfCached(name);
        return offline == null ? null : offline.getUniqueId();
    }

    public static String name(ChurosSMP plugin, UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        String stored = plugin.accounts().nameOf(uuid);
        if (stored != null && !stored.isBlank()) {
            return stored;
        }
        return uuid.toString().substring(0, 8);
    }

    public static Player online(String name) {
        return name == null ? null : Bukkit.getPlayerExact(name);
    }
}
