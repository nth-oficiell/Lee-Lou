package com.nthcore.roles;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Gestion integree des roles facon LuckPerms : roles configurables dans
 * roles.yml, prefixe, poids, heritage et permissions appliquees par
 * PermissionAttachment. Les attributions sont stockees en base.
 */
public final class RolesModule implements Module, Listener {

    public record RoleDef(String id, String prefix, int weight, boolean defaultRole,
                          List<String> inherit, List<String> permissions) {
    }

    private final NTHCore plugin;
    private final Map<String, RoleDef> definitions = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> assigned = new HashMap<>();
    private final Map<UUID, PermissionAttachment> attachments = new HashMap<>();

    public RolesModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "roles";
    }

    @Override
    public void enable() {
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("role", new RolesCommand(plugin, this));
        applyAll();
    }

    @Override
    public void disable() {
        for (UUID uuid : new ArrayList<>(attachments.keySet())) {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                detach(online, uuid);
            }
        }
        attachments.clear();
        assigned.clear();
    }

    @Override
    public void reload() {
        load();
        applyAll();
    }

    @Override
    public String status() {
        return definitions.size() + " role(s)";
    }

    private Conf conf() {
        return plugin.cfg().get("roles");
    }

    public void load() {
        definitions.clear();
        ConfigurationSection root = conf().section("roles");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            String id = key.toLowerCase(Locale.ROOT);
            String prefix = root.getString(key + ".prefix", "&7" + key);
            int weight = root.getInt(key + ".weight", 0);
            boolean def = root.getBoolean(key + ".default", false);
            List<String> inherit = lower(root.getStringList(key + ".inherit"));
            List<String> permissions = new ArrayList<>(root.getStringList(key + ".permissions"));
            definitions.put(id, new RoleDef(id, prefix, weight, def, List.copyOf(inherit), List.copyOf(permissions)));
        }
    }

    private static List<String> lower(List<String> input) {
        List<String> out = new ArrayList<>();
        for (String value : input) {
            if (value != null && !value.isBlank()) {
                out.add(value.trim().toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    // ------------------------------------------------------------ attributions

    public Set<String> assigned(UUID uuid) {
        return assigned.computeIfAbsent(uuid, id -> new HashSet<>(plugin.db().query(
                "SELECT role FROM player_roles WHERE uuid = ?", rs -> rs.getString(1), id.toString())));
    }

    public Set<String> effectiveRoles(UUID uuid) {
        Set<String> result = new LinkedHashSet<>();
        for (RoleDef def : definitions.values()) {
            if (def.defaultRole()) {
                result.add(def.id());
            }
        }
        result.addAll(assigned(uuid));
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String role : new ArrayList<>(result)) {
                RoleDef def = definitions.get(role);
                if (def == null) {
                    continue;
                }
                for (String parent : def.inherit()) {
                    if (definitions.containsKey(parent) && result.add(parent)) {
                        changed = true;
                    }
                }
            }
        }
        return result;
    }

    public RoleDef primaryRole(UUID uuid) {
        RoleDef best = null;
        for (String id : effectiveRoles(uuid)) {
            RoleDef def = definitions.get(id);
            if (def == null) {
                continue;
            }
            if (best == null || def.weight() > best.weight()) {
                best = def;
            }
        }
        return best;
    }

    /** Prefixe brut du role principal, ou chaine vide. */
    public String prefixRaw(UUID uuid) {
        RoleDef def = primaryRole(uuid);
        return def == null ? "" : def.prefix();
    }

    public boolean hasRole(UUID uuid, String role) {
        return role != null && effectiveRoles(uuid).contains(role.toLowerCase(Locale.ROOT));
    }

    public void setRoles(UUID uuid, java.util.Collection<String> roles) {
        plugin.db().update("DELETE FROM player_roles WHERE uuid = ?", uuid.toString());
        Set<String> clean = new HashSet<>();
        for (String role : roles) {
            String id = role.toLowerCase(Locale.ROOT);
            if (definitions.containsKey(id)) {
                clean.add(id);
                plugin.db().update("INSERT INTO player_roles (uuid, role) VALUES (?, ?)", uuid.toString(), id);
            }
        }
        assigned.put(uuid, clean);
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            apply(online);
        }
    }

    public void addRole(UUID uuid, String role) {
        Set<String> current = new HashSet<>(assigned(uuid));
        current.add(role.toLowerCase(Locale.ROOT));
        setRoles(uuid, current);
    }

    public void removeRole(UUID uuid, String role) {
        Set<String> current = new HashSet<>(assigned(uuid));
        current.remove(role.toLowerCase(Locale.ROOT));
        setRoles(uuid, current);
    }

    public Map<String, RoleDef> definitions() {
        return definitions;
    }

    public RoleDef definition(String id) {
        return id == null ? null : definitions.get(id.toLowerCase(Locale.ROOT));
    }

    // ------------------------------------------------------------- permissions

    public void applyAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    public void apply(Player player) {
        UUID uuid = player.getUniqueId();
        detach(player, uuid);
        PermissionAttachment attachment = player.addAttachment(plugin);
        Set<String> granted = new HashSet<>();
        for (String role : effectiveRoles(uuid)) {
            RoleDef def = definitions.get(role);
            if (def != null) {
                granted.addAll(def.permissions());
            }
        }
        for (String permission : granted) {
            try {
                attachment.setPermission(permission, true);
            } catch (IllegalArgumentException ignored) {
                // Permission inconnue : ignoree par Bukkit.
            }
        }
        attachments.put(uuid, attachment);
    }

    private void detach(Player player, UUID uuid) {
        PermissionAttachment old = attachments.remove(uuid);
        if (old != null) {
            try {
                player.removeAttachment(old);
            } catch (IllegalArgumentException ignored) {
                // Deja retire.
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        apply(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        detach(event.getPlayer(), uuid);
        assigned.remove(uuid);
    }

    // ------------------------------------------------------- edition des roles

    public boolean createRole(String id, String prefix) {
        String clean = id.toLowerCase(Locale.ROOT);
        if (definitions.containsKey(clean)) {
            return false;
        }
        conf().raw().set("roles." + clean + ".prefix", prefix);
        conf().raw().set("roles." + clean + ".weight", 5);
        conf().raw().set("roles." + clean + ".default", false);
        conf().raw().set("roles." + clean + ".inherit", new ArrayList<String>());
        conf().raw().set("roles." + clean + ".permissions", new ArrayList<String>());
        conf().save();
        load();
        return true;
    }

    public boolean deleteRole(String id) {
        String clean = id.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return false;
        }
        conf().raw().set("roles." + clean, null);
        conf().save();
        plugin.db().update("DELETE FROM player_roles WHERE role = ?", clean);
        load();
        applyAll();
        return true;
    }

    public boolean setPrefix(String id, String prefix) {
        String clean = id.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return false;
        }
        conf().raw().set("roles." + clean + ".prefix", prefix);
        conf().save();
        load();
        applyAll();
        return true;
    }

    public boolean editList(String id, String field, String value, boolean add) {
        String clean = id.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return false;
        }
        List<String> list = new ArrayList<>(conf().raw().getStringList("roles." + clean + "." + field));
        if (add) {
            if (!list.contains(value)) {
                list.add(value);
            }
        } else {
            list.remove(value);
        }
        conf().raw().set("roles." + clean + "." + field, list);
        conf().save();
        load();
        applyAll();
        return true;
    }
}
