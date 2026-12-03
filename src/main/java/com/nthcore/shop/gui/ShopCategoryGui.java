package com.nthcore.shop.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.shop.ShopCategory;
import com.nthcore.shop.ShopItem;
import com.nthcore.shop.ShopModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Articles d'une categorie, version premium : grille aeree sur 28 emplacements,
 * en-tete anime, bordures degradees et prix mis en valeur.
 */
public final class ShopCategoryGui extends PaginatedGui<ShopItem> {

    private static final List<Integer> SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43);

    private static final Material[] PATTERN = {
            Material.BLUE_STAINED_GLASS_PANE,
            Material.CYAN_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE,
            Material.BLACK_STAINED_GLASS_PANE
    };

    private final ShopModule shop;
    private final ShopCategory category;
    private int ticks;
    private boolean pulse;

    public ShopCategoryGui(NTHCore plugin, ShopModule shop, Player player, ShopCategory category) {
        super(plugin, player, SLOTS);
        this.shop = shop;
        this.category = category;
        setEntries(category.items());
    }

    @Override
    public String title() {
        return "&8» " + category.name();
    }

    @Override
    protected ItemStack entryItem(ShopItem item) {
        List<String> lore = new ArrayList<>();
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.addAll(category.description());
        if (!item.lore().isEmpty()) {
            lore.add("");
            lore.addAll(item.lore());
        }
        lore.add("");
        lore.add("&7Lot : &f" + item.amount() + " objet(s)");
        lore.add("&7Achat : &a" + Text.money(item.buy()));
        lore.add("&7Revente : &6" + Text.money(item.sell()));
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("&eClic pour choisir la quantite");
        Material material = item.material();
        return Items.of(material, item.name(), lore,
                Math.max(1, Math.min(material.getMaxStackSize(), item.amount())), false);
    }

    @Override
    protected void onEntryClick(ShopItem entry) {
        new QuantityGui(plugin, shop, player, entry, category).open();
    }

    @Override
    protected void renderExtras() {
        long min = Long.MAX_VALUE;
        for (ShopItem item : category.items()) {
            if (item.buy() > 0 && item.buy() < min) {
                min = item.buy();
            }
        }
        List<String> lore = new ArrayList<>();
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.addAll(category.description());
        lore.add("");
        lore.add("&7Articles : &f" + category.items().size());
        lore.add(min == Long.MAX_VALUE
                ? "&7Prix : &fselon l'article"
                : "&7A partir de : &a" + Text.money(min));
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        ItemStack header = pulse
                ? Items.glowButton(category.icon(), category.name(), lore)
                : Items.of(category.icon(), category.name(), lore, 1, false);
        set(4, header);
        set(2, Items.of(Material.GOLD_INGOT, "&6&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId()))), 1, true));
        set(6, Items.of(Material.KNOWLEDGE_BOOK, "&b&lBon a savoir",
                List.of("&7Les prix sont par lot complet.",
                        "&7La taxe est affichee avant l'achat.",
                        "&7Revente possible via &f/sell&7."), 1, false));
    }

    @Override
    protected String emptyLabel() {
        return "&7Aucun article dans cette categorie.";
    }

    @Override
    protected String pageLabel() {
        return "&7" + Text.plain(category.name()) + " &8• &7Page &b" + (page() + 1) + "&7/&b" + pages();
    }

    @Override
    protected void renderFooter() {
        premiumBorder();
        set(46, Items.of(Material.ARROW, "&e&lRetour",
                        List.of("&7Revenir a la boutique."), 1, false),
                event -> {
                    Fx.click(player);
                    new ShopMainGui(plugin, shop, player).open();
                });
        set(47, Items.of(Material.HOPPER, "&a&lVente rapide",
                        List.of("&7Vends tes objets.", "", "&eClic pour ouvrir"), 1, true),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.sync(() -> player.performCommand("sell"));
                });
        set(50, Items.of(Material.GOLD_NUGGET, "&e&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId()))), 1, false));
        set(51, pane(1));
        set(52, pane(2));
    }

    private ItemStack pane(int index) {
        return Items.filler(PATTERN[Math.floorMod(index, PATTERN.length)]);
    }

    /** Bordures hautes et laterales : ne touche jamais aux boutons ni a l'en-tete. */
    private void premiumBorder() {
        for (int slot = 0; slot < 9; slot++) {
            if (getInventory().getItem(slot) == null) {
                set(slot, pane(slot));
            }
        }
        for (int row = 1; row < 5; row++) {
            int left = row * 9;
            int right = left + 8;
            if (getInventory().getItem(left) == null) {
                set(left, pane(row));
            }
            if (getInventory().getItem(right) == null) {
                set(right, pane(row + 4));
            }
        }
    }

    @Override
    public boolean animated() {
        return true;
    }

    @Override
    public void tick() {
        if (++ticks % 2 != 0) {
            return;
        }
        pulse = !pulse;
        renderExtras();
    }
}
