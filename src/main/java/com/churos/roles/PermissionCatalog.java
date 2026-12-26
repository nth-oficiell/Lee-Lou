package com.churos.roles;

import com.churos.ChurosSMP;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.permissions.Permission;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Catalogue des permissions connues du serveur, proposees dans le tab
 * completion de /role et /lp ainsi que dans le selecteur GUI des roles.
 */
final class PermissionCatalog {

    /** Durees proposees pour les roles temporaires. */
    static final List<String> DURATIONS = List.of("30m", "1h", "1j", "7j", "30j");

    private PermissionCatalog() {
    }

    static List<String> all(ChurosSMP plugin) {
        Set<String> out = new TreeSet<>();
        try {
            for (Permission perm : plugin.getDescription().getPermissions()) {
                collect(perm, out);
            }
        } catch (Throwable ignored) {
            // Description sans permissions : le reste du catalogue suffit.
        }
        RolesModule roles = plugin.modules() == null ? null : plugin.modules().get("roles", RolesModule.class);
        if (roles != null) {
            for (RolesModule.RoleDef def : roles.definitions().values()) {
                out.addAll(def.permissions());
            }
        }
        try {
            ConfigurationSection kits = plugin.cfg().kits().raw().getConfigurationSection("kits");
            if (kits != null) {
                for (String id : kits.getKeys(false)) {
                    String perm = kits.getString(id + ".permission", "churos.kit." + id);
                    if (perm != null && !perm.isBlank()) {
                        out.add(perm);
                    }
                }
            }
        } catch (Throwable ignored) {
            // kits.yml illisible : pas de propositions de kits.
        }
        try {
            // Les cles YAML a points (churos.homes.limit.5) sont eclatees en
            // sections par Bukkit : getKeys(true) les recolle en chemin complet.
            for (String key : plugin.cfg().homes().deepKeys("homes.limits")) {
                if (!key.startsWith("churos.")) {
                    continue;
                }
                if (plugin.cfg().homes().raw().isConfigurationSection("homes.limits." + key)) {
                    continue;
                }
                out.add(key);
            }
        } catch (Throwable ignored) {
            // homes.yml illisible : les limites par defaut restent proposees.
        }
        for (String n : new String[]{"1", "2", "3", "5", "10", "20", "50"}) {
            out.add("churos.homes.limit." + n);
        }
        try {
            ConfigurationSection tags = plugin.cfg().main().raw().getConfigurationSection("profile.tags");
            if (tags != null) {
                for (String key : tags.getKeys(false)) {
                    String perm = tags.getString(key + ".permission", "churos.tag." + key);
                    if (perm != null && !perm.isBlank()) {
                        out.add(perm);
                    }
                }
            }
        } catch (Throwable ignored) {
            // config.yml illisible : pas de propositions de tags.
        }
        out.add("churos.*");
        out.add("churos.kit.*");
        out.add("churos.homes.limit.*");
        out.add("churos.tag.*");
        return new ArrayList<>(out);
    }

    static List<String> forRole(RolesModule module, String roleId) {
        RolesModule.RoleDef def = module == null ? null : module.definition(roleId);
        List<String> out = new ArrayList<>();
        if (def != null) {
            out.addAll(def.permissions());
        }
        Collections.sort(out);
        return out;
    }

    static List<String> inheritChoices(RolesModule module, String roleId, boolean adding) {
        RolesModule.RoleDef def = module == null ? null : module.definition(roleId);
        List<String> out = new ArrayList<>();
        if (adding) {
            out.addAll(module.definitions().keySet());
            if (def != null) {
                out.remove(def.id());
            }
            Collections.sort(out);
        } else if (def != null) {
            out.addAll(def.inherit());
            Collections.sort(out);
        }
        return out;
    }

    private static void collect(Permission perm, Set<String> out) {
        if (perm == null) {
            return;
        }
        if (perm.getName() != null && !perm.getName().isBlank()) {
            out.add(perm.getName());
        }
        if (perm.getChildren() != null) {
            for (String child : perm.getChildren().keySet()) {
                if (child != null && !child.isBlank()) {
                    out.add(child);
                }
            }
        }
    }
}
