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
                "&7Clic : acheter un lot",
                "&7Maj-clic : lot maximum",
                "&8Les prix varient selon les achats et ventes.")));

        List<ShopCategory> categories = shop.prices().categoryList();
        for (int i = 0; i < categories.size() && i < CATEGORY_SLOTS.length; i++) {
            ShopCategory category = categories.get(i);
            set(CATEGORY_SLOTS[i], categoryCard(category), event -> {
                Fx.click(player);
                shop.openCategory(player, category.id());
            });
        }

        set(28, Items.of(Material.HOPPER, "&a&lVente", List.of("&7Vendre tes objets."),
                1, false), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("sell"));
        });
        set(30, Items.of(Material.PAPER, "&e&lCommandes", List.of("&7Marche des commandes."),
                1, false), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("orders"));
        });
        set(32, Items.of(Material.GOLD_INGOT, "&6&lHotel des ventes",
                List.of("&7Objets vendus par les joueurs."), 1, false), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("ah"));
        });
        closeButton(34);
    }

    private org.bukkit.inventory.ItemStack categoryCard(ShopCategory category) {
        List<String> lore = new ArrayList<>();
        lore.addAll(category.description());
        lore.add("");
        lore.add("&eClic pour ouvrir");
        return Items.of(category.icon(), category.name(), lore, 1, false);
    }
}
