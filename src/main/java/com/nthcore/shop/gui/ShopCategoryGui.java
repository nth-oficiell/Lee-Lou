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

/** Articles d'une categorie, avec prix d'achat et de vente. */
public final class ShopCategoryGui extends PaginatedGui<ShopItem> {

    private final ShopModule shop;
    private final ShopCategory category;

    public ShopCategoryGui(NTHCore plugin, ShopModule shop, Player player, ShopCategory category) {
        super(plugin, player);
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
        List<String> lore = new ArrayList<>(category.description());
        if (!lore.isEmpty()) {
            lore.add("");
        }
        if (!item.lore().isEmpty()) {
            lore.addAll(item.lore());
            lore.add("");
        }
        lore.add("&7Lot : &f" + item.amount() + " objet(s)");
        lore.add("&7Achat : &a" + Text.money(item.buy()));
        lore.add("&7Vente : &e" + Text.money(item.sell()));
        lore.add("");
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
    protected String emptyLabel() {
        return "&7Aucun article dans cette categorie.";
    }

    @Override
    protected String pageLabel() {
        return "&7" + Text.plain(category.name()) + " &8• &7Page &b" + (page() + 1) + "&7/&b" + pages();
    }

    @Override
    protected void renderFooter() {
        backButton(46, () -> new ShopMainGui(plugin, shop, player));
        set(47, Items.button(Material.HOPPER, "&a&lVente rapide",
                        List.of("&7Vends tes objets.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.sync(() -> player.performCommand("sell"));
                });
        set(50, Items.of(Material.GOLD_NUGGET, "&e&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId())))));
    }
}
