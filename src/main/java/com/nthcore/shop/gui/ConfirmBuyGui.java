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
        premiumBorder();
        int totalItems = item.amount() * multiplier;
        long base = shop.service().basePrice(item, multiplier);
        long tax = shop.service().tax(item, multiplier);
        long total = base + tax;
        long balance = plugin.economy().balance(player.getUniqueId());

        set(4, Items.of(Material.GOLD_BLOCK, "&6&l✦ Confirmation ✦",
                List.of("&7Verifie le detail avant de valider.",
                        "&7Un clic suffit, aucun remboursement."), 1, true));

        set(11, Items.of(Material.LIME_CONCRETE, "&a&lConfirmer",
                        List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬",
                                "&7Acheter &f" + totalItems + " &7objet(s).",
                                "&7Total : &e" + Text.money(total),
                                "&7Apres achat : &a" + Text.money(Math.max(0L, balance - total)),
                                "&8▬▬▬▬▬▬▬▬▬▬▬▬",
                                "&aClic pour valider"), 1, true),
                event -> {
                    Fx.click(player);
                    if (shop.service().buy(player, item, multiplier)) {
                        new ShopCategoryGui(plugin, shop, player, category).open();
                    }
                });

        List<String> lore = new ArrayList<>();
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("&7Quantite : &f" + totalItems + " objet(s)");
        lore.add("&7Base : &f" + Text.money(base));
        lore.add("&7Taxe : &f" + Text.money(tax));
        lore.add("&7Total : &e" + Text.money(total));
        lore.add("");
        lore.add("&7Solde actuel : &a" + Text.money(balance));
        lore.add("&7Apres achat : &a" + Text.money(Math.max(0L, balance - total)));
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
        set(13, Items.of(item.material(), item.name(), lore,
                Math.max(1, Math.min(item.material().getMaxStackSize(), totalItems)), true));

        set(15, Items.of(Material.RED_CONCRETE, "&c&lAnnuler",
                        List.of("&7Revenir au choix de la quantite."), 1, false),
                event -> {
                    Fx.click(player);
                    new QuantityGui(plugin, shop, player, item, category).open();
                });

        set(22, Items.of(Material.BARRIER, "&c&lFermer",
                        List.of("&7Fermer cette interface."), 1, false),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                });
        fillEmpty(Items.filler(Material.BLACK_STAINED_GLASS_PANE));
    }

    private void premiumBorder() {
        Material[] pattern = {
                Material.BLUE_STAINED_GLASS_PANE,
                Material.CYAN_STAINED_GLASS_PANE,
                Material.PURPLE_STAINED_GLASS_PANE,
                Material.BLACK_STAINED_GLASS_PANE
        };
        for (int slot = 0; slot < 9; slot++) {
            set(slot, Items.filler(pattern[slot % pattern.length]));
        }
        set(9, Items.filler(pattern[1]));
        set(17, Items.filler(pattern[2]));
        for (int slot = 18; slot < 27; slot++) {
            set(slot, Items.filler(pattern[slot % pattern.length]));
        }
    }
}
