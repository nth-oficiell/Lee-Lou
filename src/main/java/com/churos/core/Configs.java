package com.churos.core;

import com.churos.ChurosSMP;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Charge et recharge tous les fichiers YAML du plugin. */
public final class Configs {

    private static final int CONFIG_VERSION = 7;

    public static final List<String> FILES = List.of(
            "config", "messages", "economy", "shop", "rewards", "quests",
            "calendar", "permissions", "kits", "homes", "roles", "shards", "auxcore");

    private final ChurosSMP plugin;
    private final Map<String, Conf> confs = new LinkedHashMap<>();

    public Configs(ChurosSMP plugin) {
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

    /** Met a jour les textes par defaut des anciens messages.yml. */
    private void migrateMessages() {
        Conf conf = confs.get("messages");
        if (conf == null) {
            return;
        }
        boolean changed = false;
        String oldGiven = "&aKit donne (&f{count} &aobjet(s)). Equipe-le, modifie-le puis applique ton inventaire.";
        if (oldGiven.equals(conf.raw().getString("kits.edit.given"))) {
            conf.raw().set("kits.edit.given",
                    "&aKit donne (&f{count} &aobjet(s)). Equipe-le, modifie-le puis rouvre &f/kit edit {kit} &aet applique ton inventaire.");
            changed = true;
        }
        if ("&aTab list personnalisée activée.".equals(conf.raw().getString("tab.enabled"))) {
            conf.raw().set("tab.enabled", "&aEn-tête et pied de la tab list activés.");
            changed = true;
        }
        if ("&7Tab list personnalisée désactivée.".equals(conf.raw().getString("tab.disabled"))) {
            conf.raw().set("tab.disabled", "&7En-tête et pied de la tab list désactivés.");
            changed = true;
        }
        changed |= migrateText(conf, "prefix", "&8[&b&lMatrix&f&8] &7", "&8[&b&lChuros&f&8] &7");
        changed |= migrateText(conf, "prefix", "&8[&b&lNTH&f&8] &7", "&8[&b&lChuros&f&8] &7");
        changed |= migrateText(conf, "shop.title", "&8» &b&lBoutique Matrix", "&8» &b&lBoutique Churos");
        changed |= migrateText(conf, "shop.title", "&8» &b&lBoutique NTH", "&8» &b&lBoutique Churos");
        changed |= migrateText(conf, "menu.title", "&8» &b&lMatrix SMP", "&8» &b&lCHUROS SMP");
        changed |= migrateText(conf, "menu.title", "&8» &b&lChurosSMP", "&8» &b&lCHUROS SMP");
        changed |= migrateText(conf, "general.reloaded", "&aNTHCore recharge en &f{time} ms&a.", "&aCHUROS SMP recharge en &f{time} ms&a.");
        changed |= migrateText(conf, "general.reloaded", "&aChurosSMP recharge en &f{time} ms&a.", "&aCHUROS SMP recharge en &f{time} ms&a.");
        if (changed) {
            conf.save();
            plugin.getLogger().info("Messages : textes par defaut mis a jour.");
        }
    }

    /** Remplace une ancienne valeur par defaut d'un message, sans toucher a une valeur personnalisee. */
    private static boolean migrateText(Conf conf, String path, String oldValue, String newValue) {
        if (oldValue.equals(conf.raw().getString(path))) {
            conf.raw().set(path, newValue);
            return true;
        }
        return false;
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
        boolean tabUpdated = migrateTab(conf);
        changed |= tabUpdated;
        boolean brandUpdated = migrateBrand(conf);
        changed |= brandUpdated;
        boolean menuUpdated = migrateMenu(conf);
        changed |= menuUpdated;
        boolean nametagUpdated = false;
        if (!conf.has("nametag.enabled")) {
            conf.raw().set("nametag.enabled", true);
            nametagUpdated = true;
            changed = true;
        }
        if (!conf.has("nametag.format")) {
            conf.raw().set("nametag.format", "&a{money}");
            nametagUpdated = true;
            changed = true;
        }
        // L'ancienne valeur par defaut (0.55) placait la ligne au-dessus du
        // pseudo ; elle passe maintenant en dessous, entre la tete et le nom.
        if (!conf.has("nametag.height")) {
            conf.raw().set("nametag.height", 0.05D);
            nametagUpdated = true;
            changed = true;
        } else if (Math.abs(conf.dec("nametag.height", 0D) - 0.55D) < 0.0001D) {
            conf.raw().set("nametag.height", 0.05D);
            nametagUpdated = true;
            changed = true;
        }
        if (!conf.has("nametag.scale")) {
            conf.raw().set("nametag.scale", 0.8D);
            nametagUpdated = true;
            changed = true;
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
        if (tabUpdated) {
            plugin.getLogger().info("Configuration : tab list mise a jour (en-tete/pied multi-lignes).");
        }
        if (brandUpdated) {
            plugin.getLogger().info("Configuration : marque CHUROS SMP appliquee.");
        }
        if (menuUpdated) {
            plugin.getLogger().info("Configuration : menu principal compacte (4 lignes).");
        }
        if (nametagUpdated) {
            plugin.getLogger().info("Configuration : argent en dessous du pseudo active (section nametag).");
        }
    }

    /** Recentre le menu principal par defaut (anciens slots 10-16 / 21-25 / 49). */
    private boolean migrateMenu(Conf conf) {
        if (conf.raw().getInt("menu.items.shop.slot", -1) != 10
                || conf.raw().getInt("menu.items.calendar.slot", -1) != 21
                || conf.raw().getInt("menu.items.close.slot", -1) != 49) {
            return false;
        }
        for (String key : List.of("calendar", "settings", "kits", "leaderboard", "tags")) {
            conf.raw().set("menu.items." + key + ".slot", conf.raw().getInt("menu.items." + key + ".slot") - 1);
        }
        conf.raw().set("menu.items.close.slot", 31);
        return true;
    }

    /** Remplace les anciens noms par defaut (Matrix, NTHCore) par ceux de CHUROS SMP. */
    private boolean migrateBrand(Conf conf) {
        boolean changed = false;
        changed |= migrateText(conf, "menu.title", "&8» &b&lMatrix SMP", "&8» &b&lCHUROS SMP");
        changed |= migrateText(conf, "menu.title", "&8» &b&lChurosSMP", "&8» &b&lCHUROS SMP");
        changed |= migrateText(conf, "scoreboard.title", "&8» &b&lMatrix SMP &8«", "&8» &b&lCHUROS SMP &8«");
        changed |= migrateText(conf, "scoreboard.title", "&8» &b&lChurosSMP &8«", "&8» &b&lCHUROS SMP &8«");
        List<String> oldMatrixHeader = List.of(
                "&8&m━━━━━━━━━━━━━━━━━━━━━━━━",
                "&b&l✦ &r<gradient:#22d3ee:#a855f7>&lMATRIX SMP</gradient> &b&l✦",
                "&7Bienvenue &f{player} &8• &7Rôle : {role}");
        if (oldMatrixHeader.equals(conf.raw().getStringList("tab.header"))) {
            YamlConfiguration defaults = bundledConfigDefaults();
            List<String> defaultHeader = defaults == null ? List.of() : defaults.getStringList("tab.header");
            if (!defaultHeader.isEmpty()) {
                conf.raw().set("tab.header", defaultHeader);
                changed = true;
            }
        }
        return changed;
    }

    /** Remplace l'ancien en-tete/pied par defaut et ajoute tab.max-name-length. */
    private boolean migrateTab(Conf conf) {
        boolean changed = false;
        String oldHeader = "&8» &b&lMatrix SMP &8«";
        String oldFooterConfig = "&7{online}&8/&7{max} joueurs &8• &bMatrix SMP";
        String oldFooterCode = "&7{online}&8/&7{max} joueurs &8• &bplay.nth";
        YamlConfiguration defaults = bundledConfigDefaults();
        List<String> defaultHeader = defaults == null ? List.of() : defaults.getStringList("tab.header");
        List<String> defaultFooter = defaults == null ? List.of() : defaults.getStringList("tab.footer");
        String header = conf.raw().getString("tab.header");
        if (oldHeader.equals(header) && !defaultHeader.isEmpty()) {
            conf.raw().set("tab.header", defaultHeader);
            changed = true;
        }
        String footer = conf.raw().getString("tab.footer");
        if ((oldFooterConfig.equals(footer) || oldFooterCode.equals(footer)) && !defaultFooter.isEmpty()) {
            conf.raw().set("tab.footer", defaultFooter);
            changed = true;
        }
        if (!conf.has("tab.max-name-length")) {
            conf.raw().set("tab.max-name-length", 64);
            changed = true;
        }
        return changed;
    }

    /** Valeurs par defaut du config.yml livre dans le JAR (source unique des textes de tab). */
    public YamlConfiguration bundledConfigDefaults() {
        try (InputStream stream = plugin.getResource("config.yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            return null;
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
                        empty.options().setHeader(List.of("CHUROS SMP - fichier " + name + ".yml"));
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
