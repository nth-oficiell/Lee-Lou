package com.nthcore.shop.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.shop.ShopCategory;
import com.nthcore.shop.ShopModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu principal de la boutique : une carte par categorie, centree sur deux
 * rangees, et les raccourcis (vente, commandes, hotel des ventes, fermer) sur
 * la derniere rangee. Un clic sur un article achete directement.
 */
public final class ShopMainGui extends Gui {

    private static final int MAX_CATEGORIES = 14;
    private static final int PER_ROW = 7;

    private final ShopModule shop;

    public ShopMainGui(NTHCore plugin, ShopModule shop, Player player) {
        super(plugin, player);
        this.shop = shop;
    }

    @Override
    public String title() {
        return "&8» &b&lBoutique";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.EMERALD, "&a&lBoutique", List.of(
                "&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                "&7Clic : acheter &8• &7Maj-clic : lot max &8• &7Clic droit : quantite")));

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

        int[] footer = centeredSlots(rows() - 1, 4);
        set(footer[0], Items.button(Material.HOPPER, "&a&lVente", List.of()), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("sell"));
        });
        set(footer[1], Items.button(Material.PAPER, "&e&lCommandes", List.of()), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("orders"));
        });
        set(footer[2], Items.button(Material.GOLD_INGOT, "&6&lHotel des ventes", List.of()), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("ah"));
        });
        closeButton(footer[3]);
    }

    private void placeCategory(int slot, ShopCategory category) {
        set(slot, categoryCard(category), event -> {
            Fx.click(player);
            shop.openCategory(player, category.id());
        });
    }

    private ItemStack categoryCard(ShopCategory category) {
        List<String> lore = new ArrayList<>(category.description());
        return Items.of(category.icon(), category.name(), lore, 1, false);
    }
}
