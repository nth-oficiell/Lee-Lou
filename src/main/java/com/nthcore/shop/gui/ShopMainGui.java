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

/** Menu principal de la boutique. */
public final class ShopMainGui extends Gui {

    private final ShopModule shop;

    public ShopMainGui(NTHCore plugin, ShopModule shop, Player player) {
        super(plugin, player);
        this.shop = shop;
    }

    @Override
    public String title() {
        return "&8» &b&lBoutique NTH";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.glowButton(Material.EMERALD, "&b&lBoutique NTH", List.of(
                "&7Achete des objets a prix accessible.",
                "&7Les prix PvP sont volontairement bas.",
                "",
                "&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                "&7Categories : &f" + shop.prices().categories().size())));

        int fallback = 10;
        for (ShopCategory category : shop.prices().categoryList()) {
            int slot = category.slot();
            if (slot < 9 || slot > 35) {
                slot = fallback;
            }
            while (slot == 4 || slot == 36 || slot == 40) {
                slot++;
            }
            fallback = Math.min(34, slot + 1);
            List<String> lore = new ArrayList<>(category.description());
            if (!lore.isEmpty()) {
                lore.add("");
            }
            lore.add("&7Articles : &f" + category.items().size());
            lore.add("");
            lore.add("&eClic pour ouvrir");
            set(slot, Items.glowButton(category.icon(), category.name(), lore),
                    event -> shop.openCategory(player, category.id()));
        }

        set(36, Items.button(Material.HOPPER, "&a&lVente rapide",
                        List.of("&7Vends tes objets en un clic.", "", "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.sync(() -> player.performCommand("sell"));
                });
        set(38, Items.button(Material.GOLD_INGOT, "&6&lSolde",
                        List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                                "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId())))),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.sync(() -> player.performCommand("balance"));
                });
        closeButton(40);
    }
}
