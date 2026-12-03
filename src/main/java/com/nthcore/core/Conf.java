package com.nthcore.core;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Acces typé et tolerant a un fichier YAML. Toute valeur absente retombe sur
 * la valeur par defaut fournie par l'appelant : une configuration incomplete
 * ne casse jamais le plugin.
 */
public final class Conf {

    private final File file;
    private FileConfiguration yaml;

    public Conf(File file) {
        this.file = file;
        reload();
    }

    public void reload() {
        this.yaml = YamlConfiguration.loadConfiguration(file);
    }

    public File file() {
        return file;
    }

    public FileConfiguration raw() {
        return yaml;
    }

    public boolean has(String path) {
        return yaml.contains(path);
    }

    public String str(String path, String def) {
        String value = yaml.getString(path);
        return value == null ? def : value;
    }

    public String colored(String path, String def) {
        return Text.color(str(path, def));
    }

    public int integer(String path, int def) {
        Object value = yaml.get(path);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    public long lng(String path, long def) {
        Object value = yaml.get(path);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String s) {
            try {
                return Long.parseLong(s.trim());
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    public double dec(String path, double def) {
        Object value = yaml.get(path);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String s) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    public boolean bool(String path, boolean def) {
        Object value = yaml.get(path);
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof String s) {
            return Boolean.parseBoolean(s.trim());
        }
        return def;
    }

    /** Montant configure en dollars/euros, retourne en centimes. */
    public long money(String path, String def) {
        String value = yaml.isSet(path) ? String.valueOf(yaml.get(path)) : def;
        try {
            return Text.parseMoney(value);
        } catch (NumberFormatException e) {
            try {
                return Text.parseMoney(def);
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
    }

    public List<String> strings(String path, List<String> def) {
        List<String> list = yaml.getStringList(path);
        return list.isEmpty() && !yaml.contains(path) ? def : list;
    }

    public List<String> coloredList(String path, List<String> def) {
        return Text.color(strings(path, def));
    }

    public List<Map<?, ?>> maps(String path) {
        return yaml.getMapList(path);
    }

    public Set<String> keys(String path) {
        ConfigurationSection section = yaml.getConfigurationSection(path);
        return section == null ? Set.of() : section.getKeys(false);
    }

    public Set<String> deepKeys(String path) {
        ConfigurationSection section = yaml.getConfigurationSection(path);
        return section == null ? Set.of() : section.getKeys(true);
    }

    public ConfigurationSection section(String path) {
        return yaml.getConfigurationSection(path);
    }

    public List<String> keysList(String path) {
        return new ArrayList<>(keys(path));
    }

    public void save() {
        try {
            yaml.save(file);
        } catch (IOException ignored) {
            // Les fichiers livres ne sont jamais reecrits par le plugin.
        }
    }
}
