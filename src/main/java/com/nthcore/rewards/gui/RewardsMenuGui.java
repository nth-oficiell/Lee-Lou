package com.nthcore.rewards.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.rewards.RewardsModule;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Menu central des récompenses. */
public final class RewardsMenuGui extends Gui {

    private final RewardsModule module;

    public RewardsMenuGui(NTHCore plugin, RewardsModule module, Player player) {
        super(plugin, player);
        this.module = module;
    }

    @Override
    public String title() {
        return plugin.cfg().rewards().str("menu.title", "&8» &6&lRécompenses");
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        ConfigurationSection items = plugin.cfg().rewards().section("menu.items");
        boolean dailyAvailable = module.daily() != null && module.daily().available(player);

        if (items != null) {
            for (String key : items.getKeys(false)) {
                int slot = items.getInt(key + ".slot", 22);
                Material material = Material.matchMaterial(items.getString(key + ".material", "CHEST"));
                if (material == null) {
                    material = Material.CHEST;
                }
                String name = items.getString(key + ".name", "&e" + Text.capitalize(key));
                List<String> lore = new ArrayList<>(items.getStringList(key + ".lore"));
                if (lore.isEmpty()) {
                    lore.add("&7Clique pour ouvrir.");
                }
                if (key.equalsIgnoreCase("daily")) {
                    if (dailyAvailable) {
                        lore.add("");
                        lore.add("&aDisponible maintenant !");
                    } else if (module.daily() != null) {
                        lore.add("");
                        lore.add("&7Dans &f" + Text.duration(module.daily().remaining(player)));
                    }
                }
                ItemStack item = dailyAvailable && key.equalsIgnoreCase("daily")
                        ? Items.glowButton(material, name, lore)
                        : Items.button(material, name, lore);
                set(slot, item, event -> open(key));
            }
        } else {
            defaultButton(20, Material.CLOCK, "&e&lRécompense quotidienne", "daily");
            defaultButton(22, Material.CHEST, "&c&lCalendrier de l'Avent", "calendar");
            defaultButton(24, Material.WRITTEN_BOOK, "&b&lQuêtes", "quests");
        }
        backToMenu(36);
        closeButton(40);
    }

    private void defaultButton(int slot, Material material, String name, String key) {
        set(slot, Items.button(material, name, List.of("&7Clique pour ouvrir.")), event -> open(key));
    }

    private void open(String key) {
        Fx.click(player);
        switch (key.toLowerCase()) {
            case "daily" -> module.openDaily(player);
            case "calendar", "calendrier" -> module.openCalendar(player);
            case "quests", "quetes" -> {
                player.closeInventory();
                player.performCommand("quests");
            }
            default -> {
            }
        }
    }
}
