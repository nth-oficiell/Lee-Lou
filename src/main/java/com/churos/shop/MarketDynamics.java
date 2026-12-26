package com.churos.shop;

import com.churos.ChurosSMP;
import com.churos.core.Conf;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * Economie dynamique : chaque achat fait monter le prix d'un objet, chaque
 * vente le fait baisser. La variation revient lentement vers le prix de base.
 * L'etat est sauvegarde dans market.yml (pression par materiau + date du
 * dernier amortissement).
 */
public final class MarketDynamics {

    /** Seuil en dessous duquel une pression est consideree comme nulle. */
    private static final double EPSILON = 0.001D;

    private final ChurosSMP plugin;
    private final File file;
    private final Map<Material, Double> pressures = new LinkedHashMap<>();
    private long lastDecay;

    private boolean enabled = true;
    private double minMultiplier = 0.5D;
    private double maxMultiplier = 2.0D;
    private double liquidity = 64D;
    private double sensitivity = 1.0D;
    private long halfLifeMillis = 6L * 3_600_000L;

    public MarketDynamics(ChurosSMP plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "market.yml");
        this.lastDecay = System.currentTimeMillis();
        reloadSettings();
        load();
    }

    /** Relit les reglages de shop.yml (section settings.dynamic). */
    public synchronized void reloadSettings() {
        Conf conf = plugin.cfg().shop();
        enabled = conf.bool("settings.dynamic.enabled", true);
        minMultiplier = clamp(conf.dec("settings.dynamic.min-multiplier", 0.5D), 0.1D, 1.0D);
        maxMultiplier = clamp(conf.dec("settings.dynamic.max-multiplier", 2.0D), 1.0D, 10.0D);
        liquidity = Math.max(1.0D, conf.dec("settings.dynamic.liquidity", 64D));
        sensitivity = Math.max(0.01D, conf.dec("settings.dynamic.sensitivity", 1.0D));
        double hours = Math.max(0.0D, conf.dec("settings.dynamic.half-life-hours", 6.0D));
        halfLifeMillis = (long) (hours * 3_600_000D);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public synchronized boolean enabled() {
        return enabled;
    }

    private synchronized void load() {
        if (!file.exists()) {
            return;
        }
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            long saved = yaml.getLong("last-decay", System.currentTimeMillis());
            lastDecay = saved <= 0L || saved > System.currentTimeMillis() ? System.currentTimeMillis() : saved;
            ConfigurationSection section = yaml.getConfigurationSection("pressures");
            if (section == null) {
                return;
            }
            for (String key : section.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                if (material == null) {
                    continue;
                }
                double value = section.getDouble(key, 0D);
                if (Double.isFinite(value) && Math.abs(value) > EPSILON) {
                    pressures.put(material, value);
                }
            }
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Lecture de market.yml impossible", e);
        }
    }

    /** Sauvegarde l'etat courant (appele periodiquement et a l'arret). */
    public synchronized void save() {
        decay();
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                plugin.getLogger().warning("Impossible de creer le dossier de market.yml");
                return;
            }
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("last-decay", lastDecay);
            for (Map.Entry<Material, Double> entry : pressures.entrySet()) {
                if (Math.abs(entry.getValue()) > EPSILON) {
                    yaml.set("pressures." + entry.getKey().name(), round(entry.getValue()));
                }
            }
            yaml.save(file);
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Sauvegarde de market.yml impossible", e);
        }
    }

    private static double round(double value) {
        return Math.round(value * 10_000D) / 10_000D;
    }

    /** Amortit les pressions selon le temps ecoule. */
    private void decay() {
        long now = System.currentTimeMillis();
        long elapsed = now - lastDecay;
        if (elapsed < 1000L) {
            return;
        }
        lastDecay = now;
        if (halfLifeMillis <= 0L || pressures.isEmpty()) {
            return;
        }
        double factor = Math.pow(0.5D, (double) elapsed / (double) halfLifeMillis);
        Iterator<Map.Entry<Material, Double>> iterator = pressures.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Material, Double> entry = iterator.next();
            double value = entry.getValue() * factor;
            if (Math.abs(value) < EPSILON) {
                iterator.remove();
            } else {
                entry.setValue(value);
            }
        }
    }

    /** Multiplicateur de prix actuel (1.0 = prix de base). */
    public synchronized double multiplier(Material material) {
        if (!enabled || material == null) {
            return 1.0D;
        }
        decay();
        double pressure = pressures.getOrDefault(material, 0D);
        if (pressure == 0D) {
            return 1.0D;
        }
        double value = 1.0D + (pressure / liquidity) * sensitivity;
        value = clamp(value, minMultiplier, maxMultiplier);
        // Arrondi au dix-millieme : evite les prix a 1 199,98 $ dus a l'amortissement.
        return Math.round(value * 10_000D) / 10_000D;
    }

    /** Variation en pourcentage par rapport au prix de base (arrondie). */
    public int trendPercent(Material material) {
        return (int) Math.round((multiplier(material) - 1.0D) * 100.0D);
    }

    /**
     * Ajoute une pression : positive pour un achat (le prix monte), negative
     * pour une vente (le prix baisse). L'unite est le lot de l'article.
     */
    public synchronized void record(Material material, double lots) {
        if (!enabled || material == null || lots == 0D || !Double.isFinite(lots)) {
            return;
        }
        decay();
        double maxPressure = (maxMultiplier - 1.0D) / sensitivity * liquidity;
        double minPressure = (minMultiplier - 1.0D) / sensitivity * liquidity;
        double pressure = pressures.getOrDefault(material, 0D) + lots;
        pressure = clamp(pressure, minPressure, maxPressure);
        if (Math.abs(pressure) < EPSILON) {
            pressures.remove(material);
        } else {
            pressures.put(material, pressure);
        }
    }

    /** Pression actuelle (diagnostic et tests). */
    public synchronized double pressure(Material material) {
        if (material == null) {
            return 0D;
        }
        decay();
        return pressures.getOrDefault(material, 0D);
    }
}
