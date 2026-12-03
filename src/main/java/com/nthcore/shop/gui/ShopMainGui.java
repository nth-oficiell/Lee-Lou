package com.nthcore.shop.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.shop.ShopCategory;
import com.nthcore.shop.ShopItem;
import com.nthcore.shop.ShopModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu principal de la boutique, version simple : une carte par categorie,
 * aucun sous-menu inutile. Un clic sur un article achete directement.
 */
public final class ShopMainGui extends Gui {

    private static final int[] CATEGORY_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25};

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
                "&7Clic : achete 1 lot directement.",
                "&7Maj + clic : achete le plus gros lot.")));

        List<ShopCategory> categories = shop.prices().categoryList();
        for (int i = 0; i < categories.size() && i < CATEGORY_SLOTS.length; i++) {
            ShopCategory category = categories.get(i);
            set(CATEGORY_SLOTS[i], categoryCard(category), event -> {
                Fx.click(player);
                shop.openCategory(player, category.id());
            });
        }

        set(27, Items.of(Material.HOPPER, "&a&lVente rapide", List.of(
                        "&7Vends tout ton inventaire d'un coup.",
                        "",
                        "&eClic pour ouvrir"),
                1, false), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("sell"));
        });
        set(29, Items.of(Material.PAPER, "&e&lCommandes", List.of(
                        "&7Consulte et remplis les commandes.",
                        "",
                        "&eClic pour ouvrir"),
                1, false), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("orders"));
        });
        set(31, Items.of(Material.GOLD_INGOT, "&6&lHotel des ventes", List.of(
                        "&7Achete les objets des autres joueurs.",
                        "",
                        "&eClic pour ouvrir"),
                1, false), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("ah"));
        });
        set(33, Items.of(Material.GOLD_NUGGET, "&e&lSolde", List.of(
                        "&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId()))),
                1, false));
        closeButton(35);
    }

    private org.bukkit.inventory.ItemStack categoryCard(ShopCategory category) {
        List<String> lore = new ArrayList<>();
        lore.addAll(category.description());
        lore.add("&7Articles : &f" + category.items().size());
        long min = Long.MAX_VALUE;
        for (ShopItem item : category.items()) {
            if (item.buy() > 0 && item.buy() < min) {
                min = item.buy();
            }
        }
        lore.add(min == Long.MAX_VALUE
                ? "&7Prix : &fselon l'article"
                : "&7A partir de : &a" + Text.money(min));
        lore.add("");
        lore.add("&eClic pour ouvrir");
        return Items.of(category.icon(), category.name(), lore, 1, false);
    }
}
