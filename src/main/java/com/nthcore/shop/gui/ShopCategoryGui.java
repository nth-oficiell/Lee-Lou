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
 * suite, le menu reste ouvert pour enchainer les achats. Maj-clic achete le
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
        lore.add("&7Lot : &f" + item.amount() + " &8• &7Prix : &a" + Text.money(shop.service().total(item, 1)));
        long sell = shop.prices().sellPrice(item);
        if (sell > 0) {
            lore.add("&7Revente : &6" + Text.money(sell));
        }
        int trend = shop.prices().trendPercent(item.material());
        if (trend != 0) {
            lore.add((trend > 0 ? "&cMarche : +" : "&aMarche : ") + trend + "%");
        }
        lore.add("");
        lore.add("&eClic : acheter");
        lore.add("&eMaj-clic : lot max &8• &eClic droit : quantite");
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
                "&7Clic : acheter un lot &8• &7Maj-clic : maximum")));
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
    }
}
