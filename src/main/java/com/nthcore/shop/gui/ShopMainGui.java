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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Menu principal de la boutique, version premium : bordure degradee,
 * en-tete anime, cartes de categories et raccourcis utiles.
 */
public final class ShopMainGui extends Gui {

    private static final Material[] PATTERN = {
            Material.BLUE_STAINED_GLASS_PANE,
            Material.CYAN_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE,
            Material.BLACK_STAINED_GLASS_PANE
    };

    private static final List<Integer> CONTENT = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34);

    private final ShopModule shop;
    private int ticks;
    private boolean pulse;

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
        return 6;
    }

    @Override
    public void render() {
        premiumBorder();
        set(0, corner());
        set(8, corner());
        set(4, header(pulse));
        set(2, balanceCard());
        set(6, bankCard(), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("bank"));
        });

        Set<Integer> used = new HashSet<>();
        int fallback = 0;
        for (ShopCategory category : shop.prices().categoryList()) {
            int slot = category.slot();
            if (!CONTENT.contains(slot) || used.contains(slot)) {
                while (fallback < CONTENT.size() && used.contains(CONTENT.get(fallback))) {
                    fallback++;
                }
                if (fallback >= CONTENT.size()) {
                    break;
                }
                slot = CONTENT.get(fallback);
            }
            used.add(slot);
            set(slot, categoryCard(category), event -> {
                Fx.click(player);
                shop.openCategory(player, category.id());
            });
        }
        for (int slot : CONTENT) {
            if (!used.contains(slot)) {
                set(slot, Items.filler(Material.BLACK_STAINED_GLASS_PANE));
            }
        }

        backToMenu(45);
        set(46, sellButton(), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("sell"));
        });
        closeButton(48);
        set(49, balanceButton(), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("balance"));
        });
        set(50, auctionButton(), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("ah"));
        });
        set(51, pane(1));
        set(52, pane(2));
        set(53, ordersButton(), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.sync(() -> player.performCommand("orders"));
        });
    }

    // ---------------------------------------------------------------- elements

    private ItemStack header(boolean glow) {
        List<String> lore = new ArrayList<>();
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("&7Tout ce qu'il te faut, au meilleur prix.");
        lore.add("");
        lore.add("&7Solde : &a" + Text.money(plugin.economy().balance(player.getUniqueId())));
        lore.add("&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId())));
        lore.add("&7Categories : &f" + shop.prices().categoryList().size());
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        if (glow) {
            return Items.glowButton(Material.EMERALD_BLOCK, "&b&l✦ BOUTIQUE NTH ✦", lore);
        }
        return Items.of(Material.EMERALD, "&b&l✦ BOUTIQUE NTH ✦", lore, 1, false);
    }

    private ItemStack corner() {
        return Items.of(Material.GOLD_BLOCK, "&6&l✦ NTH ✦",
                List.of("&7Boutique premium", "&8Selection officielle"), 1, true);
    }

    private ItemStack balanceCard() {
        return Items.of(Material.GOLD_INGOT, "&6&lSolde",
                List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬",
                        "&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId())),
                        "",
                        "&eClic pour voir ton solde"), 1, true);
    }

    private ItemStack bankCard() {
        return Items.of(Material.ENDER_CHEST, "&5&lBanque",
                List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬",
                        "&7Depose ou retire ton argent.",
                        "&7Solde bancaire : &6" + Text.money(plugin.economy().bank(player.getUniqueId())),
                        "",
                        "&eClic pour ouvrir la banque"), 1, true);
    }

    private ItemStack categoryCard(ShopCategory category) {
        List<String> lore = new ArrayList<>();
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.addAll(category.description());
        lore.add("");
        lore.add("&7Articles : &f" + category.items().size());
        long min = Long.MAX_VALUE;
        for (ShopItem item : category.items()) {
            if (item.buy() > 0 && item.buy() < min) {
                min = item.buy();
            }
        }
        lore.add(min == Long.MAX_VALUE
                ? "&7Prix : &fselon l'article"
                : "&7A partir de : &a" + Text.money(min));
        lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
        lore.add("&eClic pour ouvrir");
        return Items.glowButton(category.icon(), category.name(), lore);
    }

    private ItemStack sellButton() {
        return Items.of(Material.HOPPER, "&a&lVente rapide",
                List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬",
                        "&7Vends tes objets en un clic.",
                        "&7La vente se fait a la fermeture.",
                        "",
                        "&eClic pour ouvrir"), 1, true);
    }

    private ItemStack balanceButton() {
        return Items.of(Material.GOLD_NUGGET, "&e&lSolde",
                List.of("&7Especes : &a" + Text.money(plugin.economy().balance(player.getUniqueId())),
                        "&7Banque : &6" + Text.money(plugin.economy().bank(player.getUniqueId()))), 1, false);
    }

    private ItemStack auctionButton() {
        return Items.of(Material.GOLD_INGOT, "&6&lHotel des ventes",
                List.of("&7Achete les objets des autres joueurs.", "",
                        "&eClic pour ouvrir"), 1, false);
    }

    private ItemStack ordersButton() {
        return Items.of(Material.PAPER, "&e&lCommandes",
                List.of("&7Consulte et remplis les commandes.", "",
                        "&eClic pour ouvrir"), 1, false);
    }

    private ItemStack pane(int index) {
        return Items.filler(PATTERN[Math.floorMod(index, PATTERN.length)]);
    }

    private void premiumBorder() {
        for (int slot = 0; slot < 9; slot++) {
            set(slot, pane(slot));
        }
        for (int row = 1; row < rows() - 1; row++) {
            set(row * 9, pane(row));
            set(row * 9 + 8, pane(row + 4));
        }
        int last = (rows() - 1) * 9;
        for (int slot = last; slot < last + 9; slot++) {
            set(slot, pane(slot));
        }
    }

    // --------------------------------------------------------------- animation

    @Override
    public boolean animated() {
        return true;
    }

    @Override
    public void tick() {
        if (++ticks % 2 != 0) {
            return;
        }
        pulse = !pulse;
        set(4, header(pulse));
    }
}
