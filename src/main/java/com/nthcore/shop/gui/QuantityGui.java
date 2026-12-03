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
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Choix de la quantite (1x, 2x, 4x, 8x lots) avec prix total. */
public final class QuantityGui extends Gui {

    private static final int[] MULTIPLIERS = {1, 2, 4, 8};
    private static final int[] SLOTS = {20, 21, 23, 24};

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
        return "&8» &b&lChoisir une quantite";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        int maxMultiplier = shop.service().maxMultiplier(item);

        set(4, Items.of(Material.GOLD_NUGGET, "&e&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Prix unitaire : &f" + Text.money(item.buyUnit()))));

        List<String> lore = new java.util.ArrayList<>(item.lore());
        if (!lore.isEmpty()) {
            lore.add("");
        }
        lore.add("&7Objet : &f" + Text.plain(item.name()));
        lore.add("&7Prix d'achat : &a" + Text.money(item.buy()) + " &8/ " + item.amount());
        lore.add("&7Prix de vente : &e" + Text.money(item.sell()) + " &8/ " + item.amount());
        lore.add("&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId())));
        set(13, Items.of(item.material(), item.name(), lore,
                Math.max(1, Math.min(item.material().getMaxStackSize(), item.amount())), true));

        for (int i = 0; i < MULTIPLIERS.length; i++) {
            int multiplier = MULTIPLIERS[i];
            int slot = SLOTS[i];
            if (multiplier > maxMultiplier) {
                set(slot, Items.button(Material.GRAY_STAINED_GLASS_PANE, "&8Indisponible",
                        List.of("&7Quantite maximale atteinte.")));
                continue;
            }
            int totalItems = item.amount() * multiplier;
            long price = shop.service().total(item, multiplier);
            boolean affordable = plugin.economy().has(player.getUniqueId(), price);
            set(slot, Items.of(affordable ? Material.LIME_DYE : Material.RED_DYE,
                            "&a&l" + multiplier + "x &7lot(s)",
                            List.of("&7Objets : &f" + totalItems,
                                    "&7Prix : &e" + Text.money(price),
                                    "",
                                    affordable ? "&aClic pour acheter" : "&cSolde insuffisant")),
                    event -> {
                        Fx.click(player);
                        if (price >= shop.service().confirmThreshold()) {
                            new ConfirmBuyGui(plugin, shop, player, item, category, multiplier).open();
                        } else {
                            buy(multiplier);
                        }
                    });
        }

        backButton(36, () -> new ShopCategoryGui(plugin, shop, player, category));
        closeButton(40);
    }

    private void buy(int multiplier) {
        if (shop.service().buy(player, item, multiplier)) {
            new ShopCategoryGui(plugin, shop, player, category).open();
        }
    }
}
