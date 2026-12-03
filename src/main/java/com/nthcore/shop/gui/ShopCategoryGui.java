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
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Articles d'une categorie, version simple : un clic achete un lot tout de
 * suite, le menu reste ouvert pour enchainer les achats. Maj + clic achete le
 * plus gros lot abordable et le clic droit ouvre le choix de la quantite.
 */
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
        List<String> lore = new ArrayList<>();
        if (!item.lore().isEmpty()) {
            lore.addAll(item.lore());
            lore.add("");
        }
        lore.add("&7Lot : &f" + item.amount() + " objet(s)");
        lore.add("&7Prix : &a" + Text.money(shop.service().total(item, 1)));
        lore.add("&7Revente : &6" + Text.money(item.sell()));
        lore.add("");
        lore.add("&eClic : acheter 1 lot");
        lore.add("&eMaj + clic : acheter le max");
        lore.add("&eClic droit : choisir la quantite");
        Material material = item.material();
        return Items.of(material, item.name(), lore,
                Math.max(1, Math.min(material.getMaxStackSize(), item.amount())), false);
    }

    @Override
    protected void onEntryClick(ShopItem entry, InventoryClickEvent event) {
        if (event.isRightClick()) {
            new QuantityGui(plugin, shop, player, entry, category).open();
            return;
        }
        int multiplier = event.isShiftClick() ? shop.service().maxAffordableMultiplier(player, entry) : 1;
        if (multiplier <= 0) {
            Fx.error(player);
            plugin.msg().send(player, "shop.no-money", "price", Text.money(shop.service().total(entry, 1)));
            return;
        }
        buy(entry, multiplier);
    }

    private void buy(ShopItem item, int multiplier) {
        if (shop.service().buy(player, item, multiplier, false)) {
            Fx.money(player);
            refresh();
        } else {
            Fx.error(player);
        }
    }

    @Override
    protected void renderExtras() {
        set(4, Items.of(category.icon(), category.name(), List.of(
                "&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                "&7Articles : &f" + category.items().size(),
                "&7Clic = achat direct.")));
        set(0, Items.filler(Material.GRAY_STAINED_GLASS_PANE));
        set(8, Items.filler(Material.GRAY_STAINED_GLASS_PANE));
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
        set(46, Items.button(Material.ARROW, "&e&lRetour",
                        List.of("&7Revenir a la boutique.")),
                event -> {
                    Fx.click(player);
                    new ShopMainGui(plugin, shop, player).open();
                });
        set(50, Items.of(Material.HOPPER, "&a&lVente rapide",
                        List.of("&7Vendre tout ton inventaire.", "", "&eClic pour ouvrir"), 1, false),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.sync(() -> player.performCommand("sell"));
                });
        set(51, Items.of(Material.GOLD_NUGGET, "&e&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId()))), 1, false));
    }
}
