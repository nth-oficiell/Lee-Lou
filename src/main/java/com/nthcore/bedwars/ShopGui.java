package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Boutique BedWars ouverte par le villageois Marchand : les objets sont
 * vendus a l'unite (x1) et un Maj + clic en achete 64 d'un coup.
 */
public final class ShopGui extends Gui {

    private static final int BULK_AMOUNT = 64;

    private final BedWarsGame game;
    private int category;

    public ShopGui(NTHCore plugin, Player player, BedWarsGame game) {
        super(plugin, player);
        this.game = game;
    }

    @Override
    public String title() {
        return plugin.msg().text("bw.shop-title");
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.glowButton(Material.EMERALD, "&a&lBoutique BedWars", List.of(
                "&7Clic : &f1 objet &8• &7Maj + clic : &f64",
                "&7Fer : &f" + Items.count(player, Material.IRON_INGOT)
                        + " &8• &6Or : &6" + Items.count(player, Material.GOLD_INGOT),
                "&bDiamants : &b" + Items.count(player, Material.DIAMOND)
                        + " &8• &aÉmeraudes : &a" + Items.count(player, Material.EMERALD))));

        Category[] categories = Category.values();
        int[] categorySlots = centeredSlots(1, Math.min(categories.length, 7));
        for (int i = 0; i < categories.length && i < categorySlots.length; i++) {
            Category entry = categories[i];
            boolean selected = i == category;
            List<String> lore = selected
                    ? List.of("&7" + entry.description, "&aSelectionne")
                    : List.of("&7" + entry.description);
            set(categorySlots[i], Items.of(entry.icon, (selected ? "&e&l" : "&7") + entry.label, lore),
                    event -> {
                        Fx.click(player);
                        this.category = entry.ordinal();
                        refresh();
                    });
        }

        List<ShopEntry> entries = categories[Math.max(0, Math.min(categories.length - 1, category))].entries;
        int[] entrySlots = centeredSlots(2, Math.min(entries.size(), 7));
        for (int i = 0; i < entries.size() && i < entrySlots.length; i++) {
            ShopEntry entry = entries.get(i);
            set(entrySlots[i], entry.display(player, game), event -> buy(entry, event.isShiftClick()));
        }
        int[] footer = centeredSlots(3, 2);
        set(footer[0], Items.button(Material.NETHER_STAR, "&b&lAméliorations d'équipe",
                        List.of("&7Forge, armure, epee, pioche, soin et pieges.")),
                event -> {
                    Fx.click(player);
                    new UpgradeGui(plugin, player, game).open();
                });
        closeButton(footer[1]);
    }

    private void buy(ShopEntry entry, boolean shift) {
        if (!game.isPlaying(player)) {
            player.closeInventory();
            return;
        }
        int count = shift && entry.stackable() ? BULK_AMOUNT : 1;
        int price = count == BULK_AMOUNT ? entry.bulkPrice : entry.unitPrice;
        ItemStack template = entry.custom != null
                ? game.customItems().create(entry.custom) : new ItemStack(entry.material);
        if (!Items.hasSpace(player, template, count)) {
            plugin.msg().send(player, "general.no-space");
            Fx.error(player);
            return;
        }
        if (Items.count(player, entry.priceMaterial) < price) {
            plugin.msg().send(player, "bw.not-enough",
                    "item", entry.name + (count > 1 ? " x" + count : ""),
                    "price", price + " " + Text.niceMaterial(entry.priceMaterial.name()));
            Fx.error(player);
            return;
        }
        Items.remove(player, entry.priceMaterial, price);
        ItemStack product = entry.custom != null
                ? game.customItems().create(entry.custom) : new ItemStack(entry.material, count);
        Items.give(player, product);
        plugin.msg().send(player, "bw.purchased",
                "item", entry.name + (count > 1 ? " x" + count : ""));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.4f);
        refresh();
    }

    private enum Category {
        BLOCS("Blocs", "Construire et defendre.", Material.WHITE_WOOL, List.of(
                new ShopEntry(Material.WHITE_WOOL, 1, Material.IRON_INGOT, 16, "Laine"),
                new ShopEntry(Material.OAK_PLANKS, 1, Material.GOLD_INGOT, 32, "Planches"),
                new ShopEntry(Material.LADDER, 1, Material.IRON_INGOT, 32, "Echelle"),
                new ShopEntry(Material.OBSIDIAN, 1, Material.EMERALD, 32, "Obsidienne"))),
        ARMES("Armes", "Passer a l'attaque.", Material.IRON_SWORD, List.of(
                new ShopEntry(Material.STONE_SWORD, 10, Material.IRON_INGOT, 10, "Epee en pierre"),
                new ShopEntry(Material.IRON_SWORD, 7, Material.GOLD_INGOT, 7, "Epee en fer"),
                new ShopEntry(Material.DIAMOND_SWORD, 4, Material.EMERALD, 4, "Epee en diamant"),
                new ShopEntry(Material.BOW, 12, Material.GOLD_INGOT, 12, "Arc"),
                new ShopEntry(Material.ARROW, 1, Material.GOLD_INGOT, 16, "Fleche"))),
        ARMURES("Armures", "Encaisser les coups.", Material.IRON_CHESTPLATE, List.of(
                new ShopEntry(Material.CHAINMAIL_CHESTPLATE, 24, Material.IRON_INGOT, 24, "Plastron en mailles"),
                new ShopEntry(Material.IRON_CHESTPLATE, 12, Material.GOLD_INGOT, 12, "Plastron en fer"),
                new ShopEntry(Material.DIAMOND_CHESTPLATE, 6, Material.EMERALD, 6, "Plastron en diamant"))),
        OUTILS("Outils", "Miner plus vite.", Material.IRON_PICKAXE, List.of(
                new ShopEntry(Material.IRON_PICKAXE, 10, Material.IRON_INGOT, 10, "Pioche en fer"),
                new ShopEntry(Material.DIAMOND_PICKAXE, 12, Material.GOLD_INGOT, 12, "Pioche en diamant"),
                new ShopEntry(Material.SHEARS, 20, Material.IRON_INGOT, 20, "Cisailles"),
                new ShopEntry(Material.DIAMOND_AXE, 12, Material.GOLD_INGOT, 12, "Hache en diamant"))),
        NOURRITURE("Nourriture", "Tenir le coup.", Material.GOLDEN_APPLE, List.of(
                new ShopEntry(Material.GOLDEN_APPLE, 3, Material.GOLD_INGOT, 192, "Pomme doree"),
                new ShopEntry(Material.COOKED_BEEF, 1, Material.IRON_INGOT, 64, "Steak"))),
        SPECIAUX("Speciaux", "Les objets qui changent tout.", Material.TNT, List.of(
                new ShopEntry(Material.TNT, 8, Material.GOLD_INGOT, 512, "TNT"),
                new ShopEntry(Material.ENDER_PEARL, 4, Material.EMERALD, 256, "Perle de l'Ender"),
                new ShopEntry(Material.FIRE_CHARGE, 40, Material.IRON_INGOT, 2560, "Boule de feu"),
                new ShopEntry(Material.COBWEB, 1, Material.EMERALD, 32, "Toile"))),
        CUSTOM("Custom", "Objets exclusifs aux capacites speciales.", Material.NETHER_STAR, List.of(
                new ShopEntry(BedWarsCustomItems.Kind.THUNDER_BLADE),
                new ShopEntry(BedWarsCustomItems.Kind.EXPLOSIVE_BOW),
                new ShopEntry(BedWarsCustomItems.Kind.HEAL_APPLE),
                new ShopEntry(BedWarsCustomItems.Kind.RECALL_PEARL),
                new ShopEntry(BedWarsCustomItems.Kind.ICE_STAFF),
                new ShopEntry(BedWarsCustomItems.Kind.SMOKE_BOMB)));

        private final String label;
        private final String description;
        private final Material icon;
        private final List<ShopEntry> entries;

        Category(String label, String description, Material icon, List<ShopEntry> entries) {
            this.label = label;
            this.description = description;
            this.icon = icon;
            this.entries = entries;
        }
    }

    private static final class ShopEntry {
        private final Material material;
        private final int unitPrice;
        private final Material priceMaterial;
        private final int bulkPrice;
        private final String name;
        private final BedWarsCustomItems.Kind custom;

        private ShopEntry(Material material, int unitPrice, Material priceMaterial, int bulkPrice, String name) {
            this.material = material;
            this.unitPrice = unitPrice;
            this.priceMaterial = priceMaterial;
            this.bulkPrice = bulkPrice;
            this.name = name;
            this.custom = null;
        }

        private ShopEntry(BedWarsCustomItems.Kind custom) {
            this.material = custom.material();
            this.unitPrice = custom.cost();
            this.priceMaterial = custom.currency();
            this.bulkPrice = custom.cost();
            this.name = custom.plain();
            this.custom = custom;
        }

        private boolean stackable() {
            return custom == null && material.getMaxStackSize() > 1;
        }

        private ItemStack display(Player player, BedWarsGame game) {
            int have = Items.count(player, priceMaterial);
            String currency = Text.niceMaterial(priceMaterial.name());
            if (custom != null) {
                ItemStack item = game.customItems().create(custom);
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    List<String> lore = new ArrayList<>();
                    if (meta.getLore() != null) {
                        lore.addAll(meta.getLore());
                    }
                    lore.add(ChatColor.GRAY + "Prix : " + ChatColor.YELLOW + unitPrice + " " + currency);
                    lore.add(ChatColor.GRAY + "Tu as : " + ChatColor.WHITE + have);
                    if (have < unitPrice) {
                        lore.add(ChatColor.RED + "Ressources insuffisantes");
                    }
                    meta.setLore(lore);
                    item.setItemMeta(meta);
                }
                return item;
            }
            List<String> lore = new ArrayList<>();
            lore.add("&7Prix : &e" + unitPrice + " " + currency);
            lore.add("&7Tu as : &f" + have);
            if (stackable()) {
                lore.add("&7Maj + clic : &e64 &7pour &e" + bulkPrice + " " + currency);
            }
            if (have < unitPrice) {
                lore.add("&cRessources insuffisantes");
            }
            return Items.of(material, "&f" + name, lore, 1, false);
        }
    }
}
