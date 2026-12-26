package com.churos.homes;

import com.churos.ChurosSMP;
import com.churos.model.Home;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Gestion des homes : creation, suppression, limites par permission. */
public final class HomesService {

    private static final Pattern VALID_NAME = Pattern.compile("^[A-Za-z0-9_-]+$");

    private final ChurosSMP plugin;

    public HomesService(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public List<Home> homes(UUID owner) {
        return plugin.homesDao().byOwner(owner);
    }

    public Home home(UUID owner, String name) {
        return plugin.homesDao().get(owner, name);
    }

    public int count(UUID owner) {
        return plugin.homesDao().count(owner);
    }

    public int maxNameLength() {
        return Math.max(1, plugin.cfg().homes().integer("homes.max-name-length", 16));
    }

    public boolean validName(String name) {
        return name != null && !name.isBlank() && name.length() <= maxNameLength() && VALID_NAME.matcher(name).matches();
    }

    public String defaultIcon() {
        String icon = plugin.cfg().homes().str("homes.default-icon", "RED_BED");
        Material material = Material.matchMaterial(icon);
        return material == null ? "RED_BED" : material.name();
    }

    /** Limite de homes en fonction du role et des permissions reelles du joueur. */
    public int limit(Player player) {
        int defaultLimit = plugin.cfg().homes().integer("homes.default-limit", 2);
        int best = defaultLimit;
        com.churos.roles.RolesModule roles = plugin.modules() == null ? null
                : plugin.modules().get("roles", com.churos.roles.RolesModule.class);
        if (roles != null) {
            for (String roleId : roles.effectiveRoles(player.getUniqueId())) {
                String path = "homes.role-limits." + roleId;
                if (!plugin.cfg().homes().has(path)) {
                    continue;
                }
                int value = plugin.cfg().homes().integer(path, defaultLimit);
                if (value < 0) {
                    return -1;
                }
                best = Math.max(best, value);
            }
        }
        for (String permission : plugin.cfg().homes().keys("homes.limits")) {
            if (!player.hasPermission(permission)) {
                continue;
            }
            int value = plugin.cfg().homes().integer("homes.limits." + permission, defaultLimit);
            if (value < 0) {
                return -1;
            }
            best = Math.max(best, value);
        }
        return best;
    }

    public boolean reachedLimit(Player player) {
        int limit = limit(player);
        return limit >= 0 && count(player.getUniqueId()) >= limit;
    }

    /**
     * Cree ou remplace un home. Retourne false si la limite est atteinte.
     */
    public boolean sethome(Player player, String name) {
        Home existing = home(player.getUniqueId(), name);
        if (existing == null && reachedLimit(player)) {
            return false;
        }
        plugin.homesDao().save(new Home(
                existing == null ? 0 : existing.id(),
                player.getUniqueId(),
                name,
                player.getWorld().getName(),
                player.getLocation().getX(),
                player.getLocation().getY(),
                player.getLocation().getZ(),
                player.getLocation().getYaw(),
                player.getLocation().getPitch(),
                existing == null ? defaultIcon() : existing.icon()));
        return true;
    }

    public boolean delete(UUID owner, String name) {
        return plugin.homesDao().delete(owner, name);
    }

    public String normalize(String input) {
        return input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
    }
}
