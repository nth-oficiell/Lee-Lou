package com.nthcore.core;

import com.nthcore.NTHCore;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Charge et recharge tous les fichiers YAML du plugin. */
public final class Configs {

    public static final List<String> FILES = List.of(
            "config", "messages", "economy", "shop", "rewards", "quests",
            "calendar", "permissions", "kits", "homes", "roles", "shards", "auxcore");

    private final NTHCore plugin;
    private final Map<String, Conf> confs = new LinkedHashMap<>();

    public Configs(NTHCore plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Impossible de creer le dossier de donnees.");
        }
        for (String name : FILES) {
            load(name);
        }
    }

    private void load(String name) {
        File file = new File(plugin.getDataFolder(), name + ".yml");
        if (!file.exists()) {
            if (plugin.getResource(name + ".yml") != null) {
                plugin.saveResource(name + ".yml", false);
            } else {
                try {
                    if (file.createNewFile()) {
                        YamlConfiguration empty = new YamlConfiguration();
                        empty.options().setHeader(List.of("NTHCore - fichier " + name + ".yml"));
                        empty.save(file);
                    }
                } catch (IOException e) {
                    plugin.getLogger().log(Level.WARNING, "Impossible de creer " + name + ".yml", e);
                }
            }
        }
        confs.put(name, new Conf(file));
    }

    public void reloadAll() {
        for (Map.Entry<String, Conf> entry : confs.entrySet()) {
            entry.getValue().reload();
        }
        if (confs.isEmpty()) {
            loadAll();
        }
    }

    public Conf get(String name) {
        Conf conf = confs.get(name);
        if (conf == null) {
            load(name);
            conf = confs.get(name);
        }
        return conf;
    }

    public Conf main() {
        return get("config");
    }

    public Conf messages() {
        return get("messages");
    }

    public Conf economy() {
        return get("economy");
    }

    public Conf shop() {
        return get("shop");
    }

    public Conf rewards() {
        return get("rewards");
    }

    public Conf quests() {
        return get("quests");
    }

    public Conf calendar() {
        return get("calendar");
    }

    public Conf permissions() {
        return get("permissions");
    }

    public Conf kits() {
        return get("kits");
    }

    public Conf homes() {
        return get("homes");
    }
}
