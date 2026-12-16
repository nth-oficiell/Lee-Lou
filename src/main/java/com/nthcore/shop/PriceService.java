package com.nthcore.shop;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Text;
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
public final class PriceService implements com.nthcore.core.ShopBridge {

    private final NTHCore plugin;
    /** Prix de repli par mot-cle du nom de l'objet, en dollars. */
    private static final List<Tier> TIERS = List.of(
            new Tier("NETHERITE_SCRAP", 20D),
            new Tier("NETHERITE", 50D),
            new Tier("ANCIENT_DEBRIS", 30D),
            new Tier("NETHER_STAR", 30D),
            new Tier("ELYTRA", 25D),
            new Tier("TOTEM_OF_UNDYING", 25D),
            new Tier("ENCHANTED_GOLDEN_APPLE", 15D),
            new Tier("DIAMOND", 12D),
            new Tier("EMERALD", 10D),
            new Tier("ENCHANTED_BOOK", 10D),
            new Tier("SHULKER", 6D),
            // Sous-produits d'un lingot : jamais assez chers pour etre rentables.
            new Tier("NUGGET", 0.10D),
            new Tier("IRON_BARS", 0.10D),
            new Tier("GOLDEN_CARROT", 0.50D),
            new Tier("GOLDEN_APPLE", 1D),
            new Tier("GOLD", 7D),
            new Tier("IRON", 4D),
            new Tier("LAPIS", 1.2D),
            new Tier("COPPER", 1D),
            new Tier("AMETHYST", 0.9D),
            new Tier("QUARTZ", 0.9D),
            new Tier("REDSTONE", 0.7D),
            new Tier("COAL", 0.6D));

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

    public PriceService(NTHCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        categories.clear();
        byMaterial.clear();
        bestSell.clear();
        fallbackCache.clear();

        Conf conf = plugin.cfg().shop();
        buyTaxPercent = Math.max(0D, conf.dec("settings.buy-tax-percent", 0D));
        sellTaxPercent = Math.max(0D, conf.dec("settings.sell-tax-percent", 2D));
        confirmThreshold = conf.money("settings.confirm-threshold", "2000");
        maxQuantity = Math.max(1, conf.integer("settings.max-quantity", 2304));
        ordersPriority = conf.bool("settings.orders-priority", true);
        sellAnyItem = conf.bool("settings.sell-any-item", true);
        fallbackBase = Math.max(0L, conf.money("settings.fallback-sell-price", "0.05"));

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
        return item == null ? 0L : item.buy();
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
        return item == null ? 0L : item.buyUnit();
    }

    @Override
    public long sellUnit(Material material) {
        ShopItem item = bestSell.get(material);
        if (item == null) {
            return 0L;
        }
        return Math.max(0L, item.sell() / Math.max(1, item.amount()));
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
        if (item.sell() <= 0) {
            return 0L;
        }
        int bundle = Math.max(1, item.amount());
        long value = (long) (amount / bundle) * item.sell();
        int rest = amount % bundle;
        if (rest > 0) {
            value += (long) item.sell() * rest / bundle;
        }
        return value;
    }

    /** Prix unitaire de repli pour un objet absent du catalogue (0 si refuse). */
    public long fallbackPrice(Material material) {
        if (!sellAnyItem || material == null || !material.isItem()
                || FALLBACK_BLOCKED.contains(material)) {
            return 0L;
        }
        return fallbackCache.computeIfAbsent(material, this::computeFallback);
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
        // Jamais plus de 60 % du prix d'achat boutique : aucun achat-revente rentable.
        ShopItem listed = byMaterial.get(material);
        if (listed != null && listed.buyUnit() > 0) {
            unit = Math.min(unit, Math.max(1L, listed.buyUnit() * 3L / 5L));
        }
        return Math.max(0L, unit);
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
