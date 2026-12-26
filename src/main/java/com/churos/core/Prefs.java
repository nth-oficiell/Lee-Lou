package com.churos.core;

import com.churos.ChurosSMP;
import com.churos.storage.ProgressDao;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Preferences joueur (sons, notifications, barre d'action, titres).
 * Cache memoire alimente par la table settings.
 */
public final class Prefs {

    private final ChurosSMP plugin;
    private final ProgressDao dao;
    private final Map<UUID, Map<String, String>> cache = new ConcurrentHashMap<>();

    public Prefs(ChurosSMP plugin) {
        this.plugin = plugin;
        this.dao = plugin.progress();
    }

    public Map<String, String> all(UUID uuid) {
        return cache.computeIfAbsent(uuid, id -> dao.settings(id));
    }

    public String get(UUID uuid, String key, String def) {
        String value = all(uuid).get(key);
        return value == null || value.isEmpty() ? def : value;
    }

    public boolean enabled(UUID uuid, String key, boolean def) {
        return Boolean.parseBoolean(get(uuid, key, String.valueOf(def)));
    }

    public void set(UUID uuid, String key, String value) {
        all(uuid).put(key, value);
        dao.setSetting(uuid, key, value);
    }

    public boolean toggle(UUID uuid, String key, boolean def) {
        boolean value = !enabled(uuid, key, def);
        set(uuid, key, String.valueOf(value));
        return value;
    }

    public void unload(UUID uuid) {
        cache.remove(uuid);
    }

    public void clear() {
        cache.clear();
    }

    public void reload() {
        clear();
    }
}
