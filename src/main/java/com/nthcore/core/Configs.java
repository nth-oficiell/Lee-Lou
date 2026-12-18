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

    private static final int CONFIG_VERSION = 3;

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
        migrateMain();
        migrateMessages();
    }

    /** Met a jour le texte par defaut de kits.edit.given des anciens messages.yml. */
    private void migrateMessages() {
        Conf conf = confs.get("messages");
        if (conf == null) {
            return;
        }
        String old = "&aKit donne (&f{count} &aobjet(s)). Equipe-le, modifie-le puis applique ton inventaire.";
        if (old.equals(conf.raw().getString("kits.edit.given"))) {
            conf.raw().set("kits.edit.given",
                    "&aKit donne (&f{count} &aobjet(s)). Equipe-le, modifie-le puis rouvre &f/kit edit {kit} &aet applique ton inventaire.");
            conf.save();
            plugin.getLogger().info("Messages : texte kits.edit.given mis a jour.");
        }
    }

    /** Reequilibre config.yml (une seule fois) et ajoute les sections manquantes. */
    private void migrateMain() {
        Conf conf = confs.get("config");
        if (conf == null) {
            return;
        }
        int version = conf.integer("config-version", 1);
        boolean changed = false;
        boolean scaled = false;
        if (version < 2) {
            if (conf.has("orders.min-price")) {
                double value = conf.dec("orders.min-price", 0D);
                if (value > 0D) {
                    double target = value <= 1D ? value * 50D : value / 20D;
                    conf.raw().set("orders.min-price", round2(target));
                    changed = true;
                    scaled = true;
                }
            }
            if (conf.has("ah.min-price")) {
                double value = conf.dec("ah.min-price", 0D);
                if (value > 0D) {
                    double target = value <= 10D ? value * 50D : value / 20D;
                    conf.raw().set("ah.min-price", round2(target));
                    changed = true;
                    scaled = true;
                }
            }
            if (conf.has("ah.max-price")) {
                double value = conf.dec("ah.max-price", 0D);
                if (value > 10_000_000D) {
                    conf.raw().set("ah.max-price", round2(value / 20D));
                    changed = true;
                    scaled = true;
                }
            }
        }
        boolean altAdded = false;
        if (!conf.has("alt-limit")) {
            conf.raw().set("alt-limit.enabled", true);
            conf.raw().set("alt-limit.max-accounts", 3);
            conf.raw().set("alt-limit.bypass-roles", List.of("moderateur", "administrateur", "owner"));
            changed = true;
            altAdded = true;
        }
        if (version < CONFIG_VERSION) {
            conf.raw().set("config-version", CONFIG_VERSION);
            changed = true;
        }
        if (changed) {
            conf.save();
        }
        if (scaled) {
            plugin.getLogger().info("Configuration : limites orders/AH reechelonnees (economie /20).");
        }
        if (altAdded) {
            plugin.getLogger().info("Configuration : section alt-limit ajoutee (3 comptes max par IP).");
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100D) / 100D;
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
