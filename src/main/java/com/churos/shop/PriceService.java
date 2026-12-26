package com.churos.shop;

import com.churos.ChurosSMP;
import com.churos.core.Conf;
import com.churos.core.Text;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Prix et catalogue de la boutique, entierement issus de shop.yml.
 * Les prix sont convertis en centimes une seule fois, au chargement.
 */
public final class PriceService implements com.churos.core.ShopBridge {

    private final ChurosSMP plugin;
    private final MarketDynamics dynamics;
    /** Version courante des prix (3 = economie /20, base 500 000 $). */
    private static final int PRICES_VERSION = 3;
    /** Passage direct des prix d'origine (v1) a la version 3 : x1000 puis /20. */
    private static final double LEGACY_MULTIPLIER = 50D;
    /** Passage de l'echelle 10M (v2) a la version 3 : /20. */
    private static final double REBALANCE_DIVISOR = 20D;
    /** Prix de repli par mot-cle du nom de l'objet, en dollars (echelle /20). */
    private static final List<Tier> TIERS = List.of(
            new Tier("NETHERITE_SCRAP", 1_000D),
            new Tier("NETHERITE", 2_500D),
            new Tier("ANCIENT_DEBRIS", 1_500D),
            new Tier("NETHER_STAR", 1_500D),
            new Tier("ELYTRA", 1_250D),
            new Tier("TOTEM_OF_UNDYING", 1_250D),
            new Tier("ENCHANTED_GOLDEN_APPLE", 750D),
            new Tier("DIAMOND", 600D),
            new Tier("EMERALD", 500D),
            new Tier("ENCHANTED_BOOK", 500D),
            new Tier("SHULKER", 300D),
            // Sous-produits d'un lingot : jamais assez chers pour etre rentables.
            new Tier("NUGGET", 5D),
            new Tier("IRON_BARS", 5D),
            new Tier("GOLDEN_CARROT", 25D),
            new Tier("GOLDEN_APPLE", 50D),
            new Tier("GOLD", 350D),
            new Tier("IRON", 200D),
            new Tier("LAPIS", 60D),
            new Tier("COPPER", 50D),
            new Tier("AMETHYST", 45D),
            new Tier("QUARTZ", 45D),
            new Tier("REDSTONE", 35D),
            new Tier("COAL", 30D));

    /** Blocs techniques jamais revendables. */
    private static final Set<Material> FALLBACK_BLOCKED = EnumSet.of(
            Material.AIR, Material.CAVE_AIR, Material.VOID_AIR, Material.BEDROCK, Material.BARRIER,
            Material.LIGHT, Material.STRUCTURE_BLOCK, Material.STRUCTURE_VOID, Material.JIGSAW,
            Material.COMMAND_BLOCK, Material.CHAIN_COMMAND_BLOCK, Material.REPEATING_COMMAND_BLOCK,
            Material.COMMAND_BLOCK_MINECART, Material.DEBUG_STICK, Material.KNOWLEDGE_BOOK);

    private final Map<String, ShopCategory> categories = new LinkedHashMap<>();
    private final Map<Material, ShopItem> byMaterial = new LinkedHashMap<>();
    private final Map<Material, ShopItem> bestSell = new LinkedHashMap<>();
    private final Map<Material, Long> fallbackCache = new LinkedHashMap<>();

    private double buyTaxPercent;
    private double sellTaxPercent;
    private long confirmThreshold;
    private int maxQuantity;
    private boolean ordersPriority;
    private boolean sellAnyItem;
    private long fallbackBase;

    public PriceService(ChurosSMP plugin) {
        this.plugin = plugin;
        this.dynamics = new MarketDynamics(plugin);
        reload();
    }

    public void reload() {
        categories.clear();
        byMaterial.clear();
        bestSell.clear();
        fallbackCache.clear();

        Conf conf = plugin.cfg().shop();
        migrateLegacyPrices(conf);
        ensureDynamicSettings(conf);
        dynamics.reloadSettings();
        buyTaxPercent = Math.max(0D, conf.dec("settings.buy-tax-percent", 0D));
        sellTaxPercent = Math.max(0D, conf.dec("settings.sell-tax-percent", 2D));
        confirmThreshold = conf.money("settings.confirm-threshold", "100000");
        maxQuantity = Math.max(1, conf.integer("settings.max-quantity", 2304));
        ordersPriority = conf.bool("settings.orders-priority", true);
        sellAnyItem = conf.bool("settings.sell-any-item", true);
        fallbackBase = Math.max(0L, conf.money("settings.fallback-sell-price", "2.5"));

        int fallbackSlot = 10;
        for (String id : conf.keys("categories")) {
            String base = "categories." + id;
            String name = conf.colored(base + ".name", "&b" + Text.capitalize(id));
            Material icon = Material.matchMaterial(conf.str(base + ".icon", "CHEST"));
            if (icon == null) {
                icon = Material.CHEST;
            }
            int slot = conf.integer(base + ".slot", fallbackSlot);
            fallbackSlot = Math.min(44, slot + 1);
            List<String> description = conf.coloredList(base + ".description", List.of());

            List<ShopItem> items = new ArrayList<>();
            for (Map<?, ?> raw : conf.maps(base + ".items")) {
                ShopItem item = readItem(id, raw);
                if (item == null) {
                    continue;
                }
                items.add(item);
                byMaterial.putIfAbsent(item.material(), item);
                ShopItem currentBest = bestSell.get(item.material());
                if (item.sellUnit() > 0 && (currentBest == null || item.sellUnit() > currentBest.sellUnit())) {
                    bestSell.put(item.material(), item);
                }
            }
            categories.put(id, new ShopCategory(id, name, icon, slot, description, List.copyOf(items)));
        }
        plugin.getLogger().info("Boutique chargee : " + categories.size() + " categories, "
                + byMaterial.size() + " objets.");
        plugin.getLogger().info("Revente : " + (sellAnyItem
                ? "tous les objets acceptes (minimum " + Text.money(fallbackBase) + " par objet)"
                : "seulement les objets du catalogue"));
        plugin.getLogger().info("Economie dynamique : " + (dynamics.enabled() ? "active" : "desactivee") + ".");
    }

    /**
     * Reequilibre une seule fois les prix : version 1 (prix d'origine) x50,
     * version 2 (echelle 10M) /20. Articles, seuil de confirmation et prix de
     * repli suivent la meme echelle. Un fichier en version 3 n'est pas touche.
     */
    private void migrateLegacyPrices(Conf conf) {
        int version = conf.integer("settings.prices-version", 1);
        if (version >= PRICES_VERSION) {
            return;
        }
        double factor = version >= 2 ? 1D / REBALANCE_DIVISOR : LEGACY_MULTIPLIER;
        boolean changed = false;
        for (String id : conf.keys("categories")) {
            List<Map<?, ?>> rawItems = conf.maps("categories." + id + ".items");
            if (rawItems.isEmpty()) {
                continue;
            }
            List<Map<String, Object>> updated = new ArrayList<>();
            for (Map<?, ?> raw : rawItems) {
                Map<String, Object> copy = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : raw.entrySet()) {
                    copy.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                changed |= scalePrice(copy, "buy", factor);
                changed |= scalePrice(copy, "sell", factor);
                updated.add(copy);
            }
            conf.raw().set("categories." + id + ".items", updated);
        }
        changed |= scaleSetting(conf, "settings.fallback-sell-price", factor);
        changed |= scaleSetting(conf, "settings.confirm-threshold", factor);
        conf.raw().set("settings.prices-version", PRICES_VERSION);
        conf.save();
        if (changed) {
            plugin.getLogger().info("Boutique : prix reequilibres (economie /20).");
        }
    }

    /** Ajoute la section settings.dynamic aux shop.yml existants. */
    private void ensureDynamicSettings(Conf conf) {
        if (conf.has("settings.dynamic")) {
            return;
        }
        conf.raw().set("settings.dynamic.enabled", true);
        conf.raw().set("settings.dynamic.min-multiplier", 0.5);
        conf.raw().set("settings.dynamic.max-multiplier", 2.0);
        conf.raw().set("settings.dynamic.liquidity", 64);
        conf.raw().set("settings.dynamic.sensitivity", 1.0);
        conf.raw().set("settings.dynamic.half-life-hours", 6.0);
        conf.raw().set("settings.dynamic.save-interval-seconds", 60);
        conf.save();
        plugin.getLogger().info("Boutique : section settings.dynamic ajoutee.");
    }

    private boolean scaleSetting(Conf conf, String path, double factor) {
        if (!conf.has(path)) {
            return false;
        }
        double value = conf.dec(path, 0D);
        if (value <= 0D) {
            return false;
        }
        conf.raw().set(path, Math.round(value * factor * 100D) / 100D);
        return true;
    }

    private boolean scalePrice(Map<String, Object> item, String key, double factor) {
        Object raw = item.get(key);
        if (raw == null) {
            return false;
        }
        double value;
        if (raw instanceof Number number) {
            value = number.doubleValue();
        } else {
            try {
                value = Double.parseDouble(String.valueOf(raw).trim());
            } catch (NumberFormatException e) {
                return false;
            }
        }
        if (value <= 0D) {
            return false;
        }
        item.put(key, Math.round(value * factor * 100D) / 100D);
        return true;
    }

    /** Modifie le prix d'achat ou de vente d'un article dans shop.yml puis recharge. */
    public boolean updatePrice(String categoryId, Material material, boolean buy, long cents) {
        ShopCategory category = category(categoryId);
        if (category == null || material == null) {
            return false;
        }
        Conf conf = plugin.cfg().shop();
        List<Map<?, ?>> rawItems = conf.maps("categories." + categoryId + ".items");
        boolean found = false;
        List<Map<String, Object>> updated = new ArrayList<>();
        for (Map<?, ?> raw : rawItems) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : raw.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            Material item = copy.get("material") == null ? null
                    : Material.matchMaterial(String.valueOf(copy.get("material")));
            if (item == material) {
                copy.put(buy ? "buy" : "sell", Math.round(Math.max(0L, cents)) / 100D);
                found = true;
            }
            updated.add(copy);
        }
        if (!found) {
            return false;
        }
        conf.raw().set("categories." + categoryId + ".items", updated);
        conf.save();
        reload();
        return true;
    }

    private ShopItem readItem(String category, Map<?, ?> raw) {
        Object materialRaw = raw.get("material");
        if (materialRaw == null) {
            return null;
        }
        Material material = Material.matchMaterial(String.valueOf(materialRaw));
        if (material == null || material.isAir()) {
            plugin.getLogger().warning("Materiau inconnu dans shop.yml : " + materialRaw);
            return null;
        }
        int amount = Math.max(1, intValue(raw.get("amount"), 1));
        long buy = Math.max(0L, cents(raw.get("buy")));
        long sell = Math.max(0L, cents(raw.get("sell")));
        Object nameRaw = raw.get("name");
        String name = nameRaw == null ? Text.niceMaterial(material.name()) : String.valueOf(nameRaw);
        List<String> lore = new ArrayList<>();
        Object loreRaw = raw.get("lore");
        if (loreRaw instanceof List<?> list) {
            for (Object line : list) {
                lore.add(String.valueOf(line));
            }
        }
        return new ShopItem(category, material, name, amount, buy, sell, List.copyOf(lore));
    }

    private int intValue(Object value, int def) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private long cents(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return Math.round(number.doubleValue() * 100D);
        }
        try {
            return Text.parseMoney(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    // ------------------------------------------------------------- catalogue

    public ShopCategory category(String id) {
        return id == null ? null : categories.get(id.toLowerCase(Locale.ROOT));
    }

    public ShopItem item(Material material) {
        return byMaterial.get(material);
    }

    public List<ShopItem> items(String categoryId) {
        ShopCategory category = category(categoryId);
        return category == null ? List.of() : category.items();
    }

    public List<ShopItem> allItems() {
        List<ShopItem> all = new ArrayList<>();
        for (ShopCategory category : categories.values()) {
            all.addAll(category.items());
        }
        return all;
    }

    public List<String> categories() {
        return new ArrayList<>(categories.keySet());
    }

    public List<ShopCategory> categoryList() {
        return new ArrayList<>(categories.values());
    }

    public String categoryName(String id) {
        ShopCategory category = category(id);
        return category == null ? id : category.name();
    }

    public Material categoryIcon(String id) {
        ShopCategory category = category(id);
        return category == null ? Material.CHEST : category.icon();
    }

    public int categorySlot(String id) {
        ShopCategory category = category(id);
        return category == null ? 10 : category.slot();
    }

    public long buyBundle(Material material) {
        ShopItem item = item(material);
        return item == null ? 0L : buyPrice(item);
    }

    public int bundleAmount(Material material) {
        ShopItem item = item(material);
        return item == null ? 1 : item.amount();
    }

    // ---------------------------------------------------------------- bridge

    @Override
    public boolean isBuyable(Material material) {
        ShopItem item = item(material);
        return item != null && item.buy() > 0;
    }

    @Override
    public boolean isSellable(Material material) {
        return sellValue(material, 1) > 0;
    }

    @Override
    public long buyUnit(Material material) {
        ShopItem item = item(material);
        if (item == null) {
            return 0L;
        }
        return Math.round((double) buyPrice(item) / Math.max(1, item.amount()));
    }

    @Override
    public long sellUnit(Material material) {
        ShopItem item = bestSell.get(material);
        if (item == null) {
            return 0L;
        }
        return Math.max(0L, sellPrice(item) / Math.max(1, item.amount()));
    }

    /**
     * Valeur exacte de vente d'une quantite, calculee sur des lots complets.
     * Le reste est arrondi a l'inferieur : aucun achat-revente ne peut etre
     * profitable par effet d'arrondi.
     */
    public long sellValue(Material material, int amount) {
        if (material == null || amount <= 0) {
            return 0L;
        }
        ShopItem item = bestSell.get(material);
        if (item == null) {
            return fallbackPrice(material) * amount;
        }
        long bundleSell = sellPrice(item);
        if (bundleSell <= 0) {
            return 0L;
        }
        int bundle = Math.max(1, item.amount());
        long value = (long) (amount / bundle) * bundleSell;
        int rest = amount % bundle;
        if (rest > 0) {
            value += bundleSell * rest / bundle;
        }
        return value;
    }

    /** Prix unitaire de repli pour un objet absent du catalogue (0 si refuse). */
    public long fallbackPrice(Material material) {
        if (!sellAnyItem || material == null || !material.isItem()
                || FALLBACK_BLOCKED.contains(material)) {
            return 0L;
        }
        ShopItem listed = byMaterial.get(material);
        if (listed == null) {
            return fallbackCache.computeIfAbsent(material, this::computeFallback);
        }
        // Article du catalogue : le plafond suit le prix d'achat dynamique.
        return computeFallback(material);
    }

    private long computeFallback(Material material) {
        long unit = fallbackBase;
        String name = material.name();
        for (Tier tier : TIERS) {
            if (name.contains(tier.keyword())) {
                unit = Math.max(unit, Math.round(tier.dollars() * 100D));
                break;
            }
        }
        // Jamais plus de 60 % du prix d'achat unitaire boutique actuel :
        // aucun achat-revente rentable, meme si le prix de vente est a 0.
        ShopItem listed = byMaterial.get(material);
        if (listed != null && listed.buy() > 0) {
            long listedBuy = buyPrice(listed);
            if (listedBuy > 0) {
                long unitCap = Math.max(1L, listedBuy * 3L / (5L * Math.max(1, listed.amount())));
                unit = Math.min(unit, unitCap);
            }
        }
        return Math.max(0L, unit);
    }

    // ------------------------------------------------------------- dynamique

    /** Multiplicateur dynamique actuel pour ce materiau (1.0 = prix de base). */
    public double multiplier(Material material) {
        return dynamics.multiplier(material);
    }

    /** Variation en pourcentage du prix par rapport au prix de base. */
    public int trendPercent(Material material) {
        return dynamics.trendPercent(material);
    }

    /** Prix d'achat effectif d'un lot (dynamique inclus). */
    public long buyPrice(ShopItem item) {
        if (item == null || item.buy() <= 0) {
            return 0L;
        }
        return applyMultiplier(item.buy(), dynamics.multiplier(item.material()));
    }

    /** Prix de vente effectif d'un lot (dynamique inclus), toujours sous l'achat. */
    public long sellPrice(ShopItem item) {
        if (item == null || item.sell() <= 0) {
            return 0L;
        }
        double multiplier = dynamics.multiplier(item.material());
        long sell = Math.max(1L, applyMultiplier(item.sell(), multiplier));
        if (item.buy() > 0) {
            long buy = applyMultiplier(item.buy(), multiplier);
            if (sell >= buy) {
                sell = Math.max(1L, buy - 1L);
            }
        }
        return sell;
    }

    private static long applyMultiplier(long cents, double multiplier) {
        if (cents <= 0L) {
            return 0L;
        }
        return Math.max(0L, Math.round(cents * multiplier));
    }

    /** Enregistre un achat : le prix de l'objet monte. */
    public void recordBuy(ShopItem item, int totalItems) {
        if (item == null || totalItems <= 0 || item.amount() <= 0) {
            return;
        }
        dynamics.record(item.material(), (double) totalItems / item.amount());
    }

    /** Enregistre une vente a la boutique : le prix de l'objet baisse. */
    public void recordSell(Material material, int amount) {
        if (material == null || amount <= 0) {
            return;
        }
        ShopItem item = bestSell.get(material);
        if (item == null || item.sell() <= 0 || item.amount() <= 0) {
            return;
        }
        dynamics.record(material, -((double) amount / item.amount()));
    }

    /** Sauvegarde l'etat de l'economie dynamique dans market.yml. */
    public void saveDynamics() {
        dynamics.save();
    }

    private record Tier(String keyword, double dollars) {
    }

    // --------------------------------------------------------------- options

    public double buyTaxPercent() {
        return buyTaxPercent;
    }

    public double sellTaxPercent() {
        return sellTaxPercent;
    }

    public long confirmThreshold() {
        return confirmThreshold;
    }

    public int maxQuantity() {
        return maxQuantity;
    }

    public boolean ordersPriority() {
        return ordersPriority;
    }
}
