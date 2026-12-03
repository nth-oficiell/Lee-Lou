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

import java.util.List;

/** Confirmation avant un achat important. */
public final class ConfirmBuyGui extends Gui {

    private final ShopModule shop;
    private final ShopItem item;
    private final ShopCategory category;
    private final int multiplier;

    public ConfirmBuyGui(NTHCore plugin, ShopModule shop, Player player, ShopItem item,
                         ShopCategory category, int multiplier) {
        super(plugin, player);
        this.shop = shop;
        this.item = item;
        this.category = category;
        this.multiplier = multiplier;
    }

    @Override
    public String title() {
        return "&8» &e&lConfirmer l'achat";
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        int totalItems = item.amount() * multiplier;
        long total = shop.service().total(item, multiplier);
        set(11, Items.glowButton(Material.LIME_CONCRETE, "&a&lConfirmer",
                        List.of("&7Acheter &f" + totalItems + " &7objet(s).",
                                "&7Prix total : &e" + Text.money(total),
                                "",
                                "&aClic pour valider")),
                event -> {
                    Fx.click(player);
                    if (shop.service().buy(player, item, multiplier)) {
                        new ShopCategoryGui(plugin, shop, player, category).open();
                    }
                });
        set(13, Items.of(item.material(), item.name(),
                List.of("&7Quantite : &f" + totalItems,
                        "&7Prix : &e" + Text.money(total),
                        "&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId()))),
                Math.max(1, Math.min(item.material().getMaxStackSize(), totalItems)), true));
        set(15, Items.button(Material.RED_CONCRETE, "&c&lAnnuler",
                        List.of("&7Revenir au choix de la quantite.")),
                event -> {
                    Fx.click(player);
                    new QuantityGui(plugin, shop, player, item, category).open();
                });
        closeButton(22);
    }
}
