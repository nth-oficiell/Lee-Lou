package com.nthcore.shop.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.gui.PaginatedGui;
import com.nthcore.shop.ShopCategory;
import com.nthcore.shop.ShopItem;
import com.nthcore.shop.ShopModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Editeur de la boutique en GUI : categories puis prix d'achat/vente des articles. */
public final class ShopEditGui extends Gui {

    private static final int MAX_CATEGORIES = 14;
    private static final int PER_ROW = 7;

    private final ShopModule shop;

    public ShopEditGui(NTHCore plugin, ShopModule shop, Player player) {
        super(plugin, player);
        this.shop = shop;
    }

    @Override
    public String title() {
        return "&8» &c&lShop &8• &fEditeur";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.COMPARATOR, "&c&lEditeur de boutique",
                List.of("&7Choisis une categorie a modifier.")));
        List<ShopCategory> categories = shop.prices().categoryList();
        int shown = Math.min(categories.size(), MAX_CATEGORIES);
        int firstRow = Math.min(PER_ROW, shown);
        int secondRow = shown - firstRow;
        if (firstRow > 0) {
            int[] slots = centeredSlots(1, firstRow);
            for (int i = 0; i < firstRow; i++) {
                placeCategory(slots[i], categories.get(i));
            }
        }
        if (secondRow > 0) {
            int[] slots = centeredSlots(2, secondRow);
            for (int i = 0; i < secondRow; i++) {
                placeCategory(slots[i], categories.get(firstRow + i));
            }
        }
        closeButton(centeredSlots(rows() - 1, 1)[0]);
    }

    private void placeCategory(int slot, ShopCategory category) {
        set(slot, Items.of(category.icon(), category.name(),
                List.of("&7Articles : &f" + category.items().size())), event -> {
            Fx.click(player);
            new ItemsGui(plugin, shop, player, category).open();
        });
    }

    /** Liste des articles d'une categorie, clic gauche = achat, clic droit = vente. */
    public static final class ItemsGui extends PaginatedGui<ShopItem> {

        private final ShopModule shop;
        private final ShopCategory category;

        public ItemsGui(NTHCore plugin, ShopModule shop, Player player, ShopCategory category) {
            super(plugin, player);
            this.shop = shop;
            this.category = category;
            setEntries(new ArrayList<>(category.items()));
        }

        @Override
        public String title() {
            return "&8» &cEditeur &8• " + Text.plain(category.name());
        }

        @Override
        protected ItemStack entryItem(ShopItem item) {
            List<String> lore = new ArrayList<>();
            lore.add("&7Achat : &a" + Text.money(item.buy()) + " &8(lot de " + item.amount() + "&8)");
            lore.add("&7Vente : &6" + Text.money(item.sell()));
            int trend = shop.prices().trendPercent(item.material());
            if (trend != 0) {
                lore.add("&7Marche : " + (trend > 0 ? "&c+" : "&a") + trend + "% &8(achat actuel : &a"
                        + Text.money(shop.prices().buyPrice(item)) + "&8)");
            }
            lore.add("&7Clic gauche : achat &8• &7Clic droit : vente");
            return Items.of(item.material(), item.name(), lore,
                    Math.max(1, Math.min(item.material().getMaxStackSize(), item.amount())), false);
        }

        @Override
        protected void onEntryClick(ShopItem item, InventoryClickEvent event) {
            boolean buy = !event.isRightClick();
            plugin.input().askMoney(player,
                    buy ? "Nouveau prix d'ACHAT (lot de " + item.amount() + ") ?"
                            : "Nouveau prix de VENTE (lot de " + item.amount() + ") ?",
                    cents -> {
                        if (shop.setPrice(category.id(), item.material(), buy, cents)) {
                            plugin.msg().send(player, "shop.edit.updated",
                                    "item", Text.plain(item.name()),
                                    "price", Text.money(cents));
                            ShopCategory refreshed = shop.prices().category(category.id());
                            if (refreshed != null) {
                                new ItemsGui(plugin, shop, player, refreshed).open();
                            }
                        } else {
                            plugin.msg().send(player, "shop.edit.failed");
                        }
                    },
                    input -> plugin.msg().send(player, "economy.invalid-amount"));
        }

        @Override
        protected String emptyLabel() {
            return "Aucun article dans cette categorie.";
        }

        @Override
        protected void renderFooter() {
            backButton(37, () -> new ShopEditGui(plugin, shop, player));
        }
    }
}
