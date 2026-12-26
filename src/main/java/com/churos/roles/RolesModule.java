package com.churos.roles;

import com.churos.ChurosSMP;
import com.churos.core.Conf;
import com.churos.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.scheduler.BukkitTask;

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
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestion integree des roles facon LuckPerms : roles configurables dans
 * roles.yml, prefixe, poids, heritage et permissions appliquees par
 * PermissionAttachment. Les attributions sont stockees en base.
 */
public final class RolesModule implements Module, Listener {

    public record RoleDef(String id, String prefix, int weight, boolean defaultRole,
                          List<String> inherit, List<String> permissions) {
    }

    /** Valeur retournee quand aucune limite n'est definie pour ce role. */
    public static final int UNSET = -2;

    private final ChurosSMP plugin;
    private volatile Map<String, RoleDef> definitions = Map.of();
    private final Map<UUID, Set<String>> assigned = new ConcurrentHashMap<>();
    private final Map<UUID, PermissionAttachment> attachments = new ConcurrentHashMap<>();
    private BukkitTask expiryTask;

    public RolesModule(ChurosSMP plugin) {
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
        plugin.command("lp", new LpCommand(plugin, this));
        plugin.command("role-limites", new RoleLimitsCommand(plugin, this));
        expiryTask = Bukkit.getScheduler().runTaskTimer(plugin, this::cleanupExpired, 1200L, 1200L);
        applyAll();
    }

    @Override
    public void disable() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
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
        Map<String, RoleDef> loaded = new LinkedHashMap<>();
        ConfigurationSection root = conf().section("roles");
        if (root != null) {
            for (String key : root.getKeys(false)) {
                String id = key.toLowerCase(Locale.ROOT);
                String prefix = root.getString(key + ".prefix", "&7" + key);
                int weight = root.getInt(key + ".weight", 0);
                boolean def = root.getBoolean(key + ".default", false);
                List<String> inherit = lower(root.getStringList(key + ".inherit"));
                List<String> permissions = new ArrayList<>(root.getStringList(key + ".permissions"));
                loaded.put(id, new RoleDef(id, prefix, weight, def, List.copyOf(inherit), List.copyOf(permissions)));
            }
        }
        // Copie figee : les lectures depuis le thread du chat ne risquent plus de concurrence.
        definitions = loaded;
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
        return assigned.computeIfAbsent(uuid, id -> {
            Set<String> set = ConcurrentHashMap.newKeySet();
            set.addAll(plugin.db().query(
                    "SELECT role FROM player_roles WHERE uuid = ? AND (expires = 0 OR expires > ?)",
                    rs -> rs.getString(1), id.toString(), System.currentTimeMillis()));
            return set;
        });
    }

    /** Supprime les roles temporaires expires et reapplique les permissions. */
    public void cleanupExpired() {
        int removed = plugin.db().update("DELETE FROM player_roles WHERE expires > 0 AND expires <= ?",
                System.currentTimeMillis());
        if (removed > 0) {
            assigned.clear();
            applyAll();
        }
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
        Set<String> clean = ConcurrentHashMap.newKeySet();
        for (String role : roles) {
            String id = role.toLowerCase(Locale.ROOT);
            if (definitions.containsKey(id)) {
                clean.add(id);
                plugin.db().update("INSERT INTO player_roles (uuid, role, expires) VALUES (?, ?, 0)",
                        uuid.toString(), id);
            }
        }
        assigned.put(uuid, clean);
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            apply(online);
        }
    }

    public void addRole(UUID uuid, String role) {
        addRole(uuid, role, 0L);
    }

    /** Ajoute un role, temporaire si durationMillis > 0. */
    public boolean addRole(UUID uuid, String role, long durationMillis) {
        String id = role == null ? "" : role.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(id)) {
            return false;
        }
        long expires = durationMillis <= 0 ? 0L : System.currentTimeMillis() + durationMillis;
        plugin.db().update("DELETE FROM player_roles WHERE uuid = ? AND role = ?", uuid.toString(), id);
        plugin.db().update("INSERT INTO player_roles (uuid, role, expires) VALUES (?, ?, ?)",
                uuid.toString(), id, expires);
        assigned.remove(uuid);
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            apply(online);
        }
        return true;
    }

    public long roleExpiry(UUID uuid, String role) {
        Long value = plugin.db().queryOne(
                "SELECT expires FROM player_roles WHERE uuid = ? AND role = ?",
                rs -> rs.getLong(1), uuid.toString(), role.toLowerCase(Locale.ROOT));
        return value == null ? 0L : value;
    }

    public void removeRole(UUID uuid, String role) {
        String id = role == null ? "" : role.toLowerCase(Locale.ROOT);
        plugin.db().update("DELETE FROM player_roles WHERE uuid = ? AND role = ?", uuid.toString(), id);
        Set<String> current = assigned.get(uuid);
        if (current != null) {
            current.remove(id);
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            apply(online);
        }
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
        if (id == null) {
            return false;
        }
        String clean = id.toLowerCase(Locale.ROOT);
        if (!clean.matches("[a-z0-9_-]{1,32}") || definitions.containsKey(clean)) {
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
        assigned.clear();
        load();
        applyAll();
        return true;
    }

    public boolean setWeight(String id, int weight) {
        String clean = id.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return false;
        }
        conf().raw().set("roles." + clean + ".weight", weight);
        conf().save();
        load();
        applyAll();
        return true;
    }

    public boolean setDefaultRole(String id, boolean value) {
        String clean = id.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return false;
        }
        conf().raw().set("roles." + clean + ".default", value);
        conf().save();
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

    // --------------------------------------------------------------- limites

    private Conf limitConf(String type) {
        return switch (type) {
            case "homes" -> plugin.cfg().homes();
            case "kits" -> plugin.cfg().kits();
            default -> plugin.cfg().main();
        };
    }

    private String limitPath(String roleId, String type) {
        String clean = roleId.toLowerCase(Locale.ROOT);
        return switch (type) {
            case "homes" -> "homes.role-limits." + clean;
            case "kits" -> "role-limits." + clean;
            default -> "ah.role-limits." + clean;
        };
    }

    /** Limite d'un role pour homes, kits ou ah ; UNSET si aucune limite n'est definie. */
    public int limit(String roleId, String type) {
        if (roleId == null) {
            return UNSET;
        }
        String clean = roleId.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return UNSET;
        }
        Conf conf = limitConf(type);
        String path = limitPath(clean, type);
        if (!conf.has(path)) {
            return UNSET;
        }
        return conf.integer(path, UNSET);
    }

    /** Modifie (ou retire si value null) la limite d'un role. */
    public void setLimit(String roleId, String type, Integer value) {
        if (roleId == null) {
            return;
        }
        String clean = roleId.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(clean)) {
            return;
        }
        Conf conf = limitConf(type);
        conf.raw().set(limitPath(clean, type), value);
        conf.save();
    }

    /** Meilleure limite effective du joueur parmi ses roles (-1 = illimite). */
    public int effectiveLimit(Player player, String type, int fallback) {
        int best = fallback;
        for (String role : effectiveRoles(player.getUniqueId())) {
            int value = limit(role, type);
            if (value == UNSET) {
                continue;
            }
            if (value < 0) {
                return -1;
            }
            best = Math.max(best, value);
        }
        return best;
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
