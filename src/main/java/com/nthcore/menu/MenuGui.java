package com.nthcore.menu;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Menu central configurable, avec cadre anime. */
public final class MenuGui extends Gui {

    private static final Material[] PALETTE = {
            Material.CYAN_STAINED_GLASS_PANE,
            Material.BLUE_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE
    };

    private final List<Integer> border = new ArrayList<>();
    private final Set<Integer> occupied = new HashSet<>();
    private int frame;

    public MenuGui(NTHCore plugin, Player player) {
        super(plugin, player);
        computeBorder();
    }

    private void computeBorder() {
        for (int slot = 0; slot < 9; slot++) {
            border.add(slot);
        }
        for (int slot = 45; slot < 54; slot++) {
            border.add(slot);
        }
        for (int row = 1; row < 5; row++) {
            border.add(row * 9);
            border.add(row * 9 + 8);
        }
    }

    @Override
    public String title() {
        return plugin.cfg().main().str("menu.title", "&8» &b&lNTHCore");
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame(Items.filler(PALETTE[frame % PALETTE.length]));
        occupied.clear();
        ConfigurationSection section = plugin.cfg().main().section("menu.items");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                int slot = section.getInt(key + ".slot", -1);
                if (slot < 0 || slot >= 54) {
                    continue;
                }
                Material material = Material.matchMaterial(section.getString(key + ".material", "STONE"));
                if (material == null) {
                    plugin.getLogger().warning("Menu : materiau inconnu pour '" + key + "'.");
                    continue;
                }
                String name = section.getString(key + ".name", "&f" + key);
                List<String> lore = section.getStringList(key + ".lore");
                String command = section.getString(key + ".command", "");
                ItemStack item = Items.of(material, name, lore);
                occupied.add(slot);
                set(slot, item, event -> {
                    Fx.click(player);
                    player.closeInventory();
                    if (command == null || command.isBlank()) {
                        return;
                    }
                    plugin.later(() -> player.performCommand(command), 1L);
                });
            }
        }
        fillEmpty(Items.filler(Material.BLACK_STAINED_GLASS_PANE));
        set(4, Items.button(Material.NETHER_STAR, "&b&lNTHCore",
                List.of("&7Menu principal du serveur.",
                        "&7Choisis une fonctionnalite.",
                        "",
                        "&8NTHCore • Paper 1.21.11")));
    }

    @Override
    public boolean animated() {
        return true;
    }

    @Override
    public void tick() {
        frame++;
        ItemStack filler = Items.filler(PALETTE[frame % PALETTE.length]);
        for (int slot : border) {
            if (!occupied.contains(slot) && getInventory() != null && slot < getInventory().getSize()) {
                set(slot, filler.clone());
            }
        }
    }
}
