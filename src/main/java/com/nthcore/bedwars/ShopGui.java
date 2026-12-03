package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Boutique BedWars : achats payes avec les ressources ramassees. */
public final class ShopGui extends Gui {

    private static final int[] SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};
    private static final int[] CATEGORY_SLOTS = {10, 11, 12, 13, 14, 15};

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
        return 6;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.glowButton(Material.EMERALD, "&a&lBoutique BedWars", List.of(
                "&7Achete avec le fer, l'or, les diamants",
                "&7et les emeraudes de ta base.",
                "",
                "&7Fer : &f" + Items.count(player, Material.IRON_INGOT),
                "&7Or : &6" + Items.count(player, Material.GOLD_INGOT),
                "&7Diamants : &b" + Items.count(player, Material.DIAMOND),
                "&7Emeraudes : &a" + Items.count(player, Material.EMERALD))));

        Category[] categories = Category.values();
        for (int i = 0; i < CATEGORY_SLOTS.length && i < categories.length; i++) {
            Category entry = categories[i];
            boolean selected = i == category;
            set(CATEGORY_SLOTS[i], Items.of(entry.icon, (selected ? "&e&l" : "&7") + entry.label,
                            List.of("&7" + entry.description, "", selected ? "&aSelectionne" : "&eClic pour voir")),
                    event -> {
                        Fx.click(player);
                        this.category = entry.ordinal();
                        refresh();
                    });
        }

        List<ShopEntry> entries = categories[Math.max(0, Math.min(categories.length - 1, category))].entries;
        for (int i = 0; i < entries.size() && i < SLOTS.length; i++) {
            ShopEntry entry = entries.get(i);
            set(SLOTS[i], entry.display(player), event -> buy(entry));
        }
        set(48, Items.button(Material.NETHER_STAR, "&b&lAméliorations d'équipe", List.of(
                        "&7Forge, armure, épée, pioche, soin et respawn.",
                        "&7Achète aussi des pièges pour ta base.",
                        "",
                        "&eClic pour ouvrir")),
                event -> {
                    Fx.click(player);
                    new UpgradeGui(plugin, player, game).open();
                });
        closeButton(49);
    }

    private void buy(ShopEntry entry) {
        if (!game.isPlaying(player)) {
            player.closeInventory();
            return;
        }
        if (!Items.hasSpace(player, new ItemStack(entry.material, entry.amount), entry.amount)) {
            plugin.msg().send(player, "bw.not-enough", "item", entry.name, "price", "place");
            Fx.error(player);
            return;
        }
        if (Items.count(player, entry.priceMaterial) < entry.price) {
            plugin.msg().send(player, "bw.not-enough",
                    "item", entry.name,
                    "price", entry.price + " " + Text.niceMaterial(entry.priceMaterial.name()));
            Fx.error(player);
            return;
        }
        Items.remove(player, entry.priceMaterial, entry.price);
        ItemStack item = entry.build();
        Items.give(player, item);
        plugin.msg().send(player, "bw.purchased", "item", entry.name);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.4f);
        refresh();
    }

    private enum Category {
        BLOCS("Blocs", "Construire et defendre.", Material.WHITE_WOOL, List.of(
                new ShopEntry(Material.WHITE_WOOL, 16, Material.IRON_INGOT, 4, "Laine x16"),
                new ShopEntry(Material.OAK_PLANKS, 8, Material.GOLD_INGOT, 4, "Planches x8"),
                new ShopEntry(Material.LADDER, 8, Material.IRON_INGOT, 4, "Echelles x8"),
                new ShopEntry(Material.OBSIDIAN, 4, Material.EMERALD, 2, "Obsidienne x4"))),
        ARMES("Armes", "Passer a l'attaque.", Material.IRON_SWORD, List.of(
                new ShopEntry(Material.STONE_SWORD, 1, Material.IRON_INGOT, 10, "Epee en pierre"),
                new ShopEntry(Material.IRON_SWORD, 1, Material.GOLD_INGOT, 7, "Epee en fer"),
                new ShopEntry(Material.DIAMOND_SWORD, 1, Material.EMERALD, 4, "Epee en diamant"),
                new ShopEntry(Material.BOW, 1, Material.GOLD_INGOT, 12, "Arc"),
                new ShopEntry(Material.ARROW, 8, Material.GOLD_INGOT, 2, "Fleches x8"))),
        ARMURES("Armures", "Encaisser les coups.", Material.IRON_CHESTPLATE, List.of(
                new ShopEntry(Material.CHAINMAIL_CHESTPLATE, 1, Material.IRON_INGOT, 24, "Plastron en mailles"),
                new ShopEntry(Material.IRON_CHESTPLATE, 1, Material.GOLD_INGOT, 12, "Plastron en fer"),
                new ShopEntry(Material.DIAMOND_CHESTPLATE, 1, Material.EMERALD, 6, "Plastron en diamant"))),
        OUTILS("Outils", "Miner plus vite.", Material.IRON_PICKAXE, List.of(
                new ShopEntry(Material.IRON_PICKAXE, 1, Material.IRON_INGOT, 10, "Pioche en fer"),
                new ShopEntry(Material.DIAMOND_PICKAXE, 1, Material.GOLD_INGOT, 12, "Pioche en diamant"),
                new ShopEntry(Material.SHEARS, 1, Material.IRON_INGOT, 20, "Cisailles"),
                new ShopEntry(Material.DIAMOND_AXE, 1, Material.GOLD_INGOT, 12, "Hache en diamant"))),
        NOURRITURE("Nourriture", "Tenir le coup.", Material.GOLDEN_APPLE, List.of(
                new ShopEntry(Material.GOLDEN_APPLE, 1, Material.GOLD_INGOT, 3, "Pomme doree"),
                new ShopEntry(Material.COOKED_BEEF, 8, Material.IRON_INGOT, 8, "Steak x8"))),
        SPECIAUX("Speciaux", "Les objets qui changent tout.", Material.TNT, List.of(
                new ShopEntry(Material.TNT, 1, Material.GOLD_INGOT, 8, "TNT"),
                new ShopEntry(Material.ENDER_PEARL, 1, Material.EMERALD, 4, "Perle de l'Ender"),
                new ShopEntry(Material.FIRE_CHARGE, 1, Material.IRON_INGOT, 40, "Boule de feu"),
                new ShopEntry(Material.COBWEB, 4, Material.EMERALD, 2, "Toiles x4")));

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
        private final int amount;
        private final Material priceMaterial;
        private final int price;
        private final String name;

        private ShopEntry(Material material, int amount, Material priceMaterial, int price, String name) {
            this.material = material;
            this.amount = amount;
            this.priceMaterial = priceMaterial;
            this.price = price;
            this.name = name;
        }

        private ItemStack build() {
            return new ItemStack(material, amount);
        }

        private ItemStack display(Player player) {
            List<String> lore = new ArrayList<>();
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add("&7Quantite : &f" + amount);
            lore.add("&7Prix : &e" + price + " " + Text.niceMaterial(priceMaterial.name()));
            lore.add("&7Tu as : &f" + Items.count(player, priceMaterial));
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add(Items.count(player, priceMaterial) >= price ? "&aClic pour acheter" : "&cRessources insuffisantes");
            return Items.of(material, "&f" + name, lore, Math.max(1, Math.min(material.getMaxStackSize(), amount)), false);
        }
    }
}
