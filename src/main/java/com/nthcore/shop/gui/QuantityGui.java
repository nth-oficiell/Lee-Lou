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

/** Choix de la quantite (1x, 2x, 4x, 8x lots) avec prix detaille. */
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
        premiumBorder();
        int maxMultiplier = shop.service().maxMultiplier(item);

        List<String> headerLore = new ArrayList<>();
        headerLore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
        headerLore.add("&7Article : &f" + Text.plain(item.name()));
        headerLore.add("&7Lot de base : &f" + item.amount() + " objet(s)");
        headerLore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
        set(4, Items.glowButton(item.material(), "&b&l" + Text.plain(item.name()), headerLore));

        set(2, Items.of(Material.GOLD_INGOT, "&6&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId()))), 1, true));
        set(6, Items.of(Material.EMERALD, "&a&lPrix unitaire",
                List.of("&7Achat : &a" + Text.money(item.buyUnit()),
                        "&7Revente : &6" + Text.money(item.sellUnit())), 1, false));

        List<String> lore = new ArrayList<>(item.lore());
        if (!lore.isEmpty()) {
            lore.add("");
        }
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("&7Objet : &f" + Text.plain(item.name()));
        lore.add("&7Prix d'achat : &a" + Text.money(item.buy()) + " &8/ " + item.amount());
        lore.add("&7Prix de revente : &6" + Text.money(item.sell()) + " &8/ " + item.amount());
        lore.add("&7Taxe boutique : &e" + shop.prices().buyTaxPercent() + "%");
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
        set(13, Items.of(item.material(), item.name(), lore,
                Math.max(1, Math.min(item.material().getMaxStackSize(), item.amount())), true));

        set(22, Items.of(Material.KNOWLEDGE_BOOK, "&b&lRecapitulatif",
                List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬",
                        "&7Prix affiche = base + taxe.",
                        "&7La taxe est prelevee a l'achat.",
                        "&7Les objets arrivent directement",
                        "&7dans ton inventaire.",
                        "&8▬▬▬▬▬▬▬▬▬▬▬▬"), 1, false));

        for (int i = 0; i < MULTIPLIERS.length; i++) {
            int multiplier = MULTIPLIERS[i];
            int slot = SLOTS[i];
            if (multiplier > maxMultiplier) {
                set(slot, Items.of(Material.GRAY_STAINED_GLASS_PANE, "&8&l" + multiplier + "x indisponible",
                        List.of("&7Quantite maximale atteinte."), 1, false));
                continue;
            }
            int totalItems = item.amount() * multiplier;
            long base = shop.service().basePrice(item, multiplier);
            long tax = shop.service().tax(item, multiplier);
            long price = base + tax;
            boolean affordable = plugin.economy().has(player.getUniqueId(), price);
            long after = plugin.economy().balance(player.getUniqueId()) - price;
            List<String> cardLore = new ArrayList<>();
            cardLore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            cardLore.add("&7Objets : &f" + totalItems);
            cardLore.add("&7Base : &f" + Text.money(base));
            cardLore.add("&7Taxe : &f" + Text.money(tax));
            cardLore.add("&7Total : &e" + Text.money(price));
            cardLore.add("");
            cardLore.add(affordable
                    ? "&7Apres achat : &a" + Text.money(Math.max(0L, after))
                    : "&7Apres achat : &c" + Text.money(Math.max(0L, after)));
            cardLore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            cardLore.add(affordable ? "&aClic pour acheter" : "&cSolde insuffisant");
            Material material = affordable ? Material.LIME_CONCRETE : Material.RED_CONCRETE;
            set(slot, Items.of(material, (affordable ? "&a&l" : "&c&l") + multiplier + "x &7lot(s)",
                            cardLore, 1, affordable),
                    event -> {
                        Fx.click(player);
                        if (price >= shop.service().confirmThreshold()) {
                            new ConfirmBuyGui(plugin, shop, player, item, category, multiplier).open();
                        } else {
                            buy(multiplier);
                        }
                    });
        }

        set(30, Items.of(Material.EXPERIENCE_BOTTLE, "&e&lTaxe",
                List.of("&7Taxe d'achat : &f" + shop.prices().buyTaxPercent() + "%",
                        "&7Deja incluse dans le total."), 1, false));
        set(31, Items.of(Material.CHEST, "&b&lLivraison",
                List.of("&7Les objets sont donnes",
                        "&7immediatement apres l'achat."), 1, false));
        set(36, Items.of(Material.ARROW, "&e&lRetour",
                        List.of("&7Revenir aux articles."), 1, false),
                event -> {
                    Fx.click(player);
                    new ShopCategoryGui(plugin, shop, player, category).open();
                });
        set(40, Items.of(Material.BARRIER, "&c&lFermer",
                        List.of("&7Fermer cette interface."), 1, false),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                });
        fillEmpty(Items.filler(Material.BLACK_STAINED_GLASS_PANE));
    }

    private void buy(int multiplier) {
        if (shop.service().buy(player, item, multiplier)) {
            new ShopCategoryGui(plugin, shop, player, category).open();
        }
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
        for (int row = 1; row < 4; row++) {
            set(row * 9, Items.filler(pattern[row % pattern.length]));
            set(row * 9 + 8, Items.filler(pattern[(row + 4) % pattern.length]));
        }
        for (int slot = 36; slot < 45; slot++) {
            set(slot, Items.filler(pattern[slot % pattern.length]));
        }
    }
}
