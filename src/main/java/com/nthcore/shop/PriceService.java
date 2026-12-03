package com.nthcore.shop;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Text;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Prix et catalogue de la boutique, entierement issus de shop.yml.
 * Les prix sont convertis en centimes une seule fois, au chargement.
 */
public final class PriceService implements com.nthcore.core.ShopBridge {

    private final NTHCore plugin;
    private final Map<String, ShopCategory> categories = new LinkedHashMap<>();
    private final Map<Material, ShopItem> byMaterial = new LinkedHashMap<>();
    private final Map<Material, ShopItem> bestSell = new LinkedHashMap<>();

    private double buyTaxPercent;
    private double sellTaxPercent;
    private long confirmThreshold;
    private int maxQuantity;
    private boolean ordersPriority;

    public PriceService(NTHCore plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        categories.clear();
        byMaterial.clear();
        bestSell.clear();

        Conf conf = plugin.cfg().shop();
        buyTaxPercent = Math.max(0D, conf.dec("settings.buy-tax-percent", 0D));
        sellTaxPercent = Math.max(0D, conf.dec("settings.sell-tax-percent", 2D));
        confirmThreshold = conf.money("settings.confirm-threshold", "2000");
        maxQuantity = Math.max(1, conf.integer("settings.max-quantity", 2304));
        ordersPriority = conf.bool("settings.orders-priority", true);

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
        return sellUnit(material) > 0;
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
        ShopItem item = bestSell.get(material);
        if (item == null || item.sell() <= 0 || amount <= 0) {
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
