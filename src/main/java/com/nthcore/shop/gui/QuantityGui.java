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

/** Choix de la quantite (1, 2, 4 ou 8 lots) avec prix detaille. */
public final class QuantityGui extends Gui {

    private static final int[] MULTIPLIERS = {1, 2, 4, 8};
    private static final int[] SLOTS = {10, 12, 14, 16};

    private final ShopModule shop;
    private final ShopItem item;
    private final ShopCategory category;

    public QuantityGui(NTHCore plugin, ShopModule shop, Player player, ShopItem item, ShopCategory category) {
        super(plugin, player);
        this.shop = shop;
        this.item = item;
        this.category = category;
    }

    @Override
    public String title() {
        return "&8» &b&lQuantite";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        int maxMultiplier = shop.service().maxMultiplier(item);

        List<String> header = new ArrayList<>();
        header.add("&7Lot de base : &f" + item.amount() + " objet(s)");
        header.add("&7Prix : &a" + Text.money(shop.service().total(item, 1)) + " &8/ lot");
        long sell = shop.prices().sellPrice(item);
        if (sell > 0) {
            header.add("&7Revente : &6" + Text.money(sell));
        }
        int trend = shop.prices().trendPercent(item.material());
        if (trend != 0) {
            header.add((trend > 0 ? "&cMarche : +" : "&aMarche : ") + trend + "%");
        }
        header.add("");
        header.add("&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId())));
        set(4, Items.of(item.material(), item.name(), header,
                Math.max(1, Math.min(item.material().getMaxStackSize(), item.amount())), true));

        for (int i = 0; i < MULTIPLIERS.length; i++) {
            int multiplier = MULTIPLIERS[i];
            int slot = SLOTS[i];
            if (multiplier > maxMultiplier) {
                set(slot, Items.of(Material.GRAY_STAINED_GLASS_PANE, "&8" + multiplier + " lots",
                        List.of("&7Quantite maximale atteinte."), 1, false));
                continue;
            }
            int totalItems = item.amount() * multiplier;
            long price = shop.service().total(item, multiplier);
            boolean affordable = plugin.economy().has(player.getUniqueId(), price);
            long after = Math.max(0L, plugin.economy().balance(player.getUniqueId()) - price);
            List<String> lore = List.of(
                    "&7Objets : &f" + totalItems,
                    "&7Total : &e" + Text.money(price),
                    "&7Apres achat : " + (affordable ? "&a" : "&c") + Text.money(after),
                    "",
                    affordable ? "&aClic pour acheter" : "&cSolde insuffisant");
            set(slot, Items.of(affordable ? Material.LIME_CONCRETE : Material.RED_CONCRETE,
                            (affordable ? "&a&l" : "&c&l") + (multiplier == 1 ? "1 lot" : multiplier + " lots"),
                            lore, 1, affordable),
                    event -> {
                        Fx.click(player);
                        if (price >= shop.service().confirmThreshold()) {
                            new ConfirmBuyGui(plugin, shop, player, item, category, multiplier).open();
                        } else {
                            buy(multiplier);
                        }
                    });
        }

        set(28, Items.button(Material.ARROW, "&e&lRetour",
                        List.of("&7Revenir aux articles.")),
                event -> {
                    Fx.click(player);
                    new ShopCategoryGui(plugin, shop, player, category).open();
                });
        closeButton(32);
    }

    private void buy(int multiplier) {
        if (shop.service().buy(player, item, multiplier)) {
            new ShopCategoryGui(plugin, shop, player, category).open();
        }
    }
}
