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

/** Menu central des récompenses, compact (3 lignes, contenu centre). */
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
        ConfigurationSection items = plugin.cfg().rewards().section("menu.items");
        if (items == null) {
            return 3;
        }
        for (String key : items.getKeys(false)) {
            if (items.getInt(key + ".slot", 0) >= 27) {
                return 4;
            }
        }
        return 3;
    }

    @Override
    public void render() {
        frame();
        int lastRow = rows() - 1;
        ConfigurationSection items = plugin.cfg().rewards().section("menu.items");
        boolean dailyAvailable = module.daily() != null && module.daily().available(player);

        if (items != null) {
            List<String> keys = new ArrayList<>(items.getKeys(false));
            // Ancienne disposition par defaut (slots 20 et 22) : entrees centrees.
            boolean legacy = keys.size() == 2
                    && items.getInt("daily.slot", -1) == 20
                    && items.getInt("calendar.slot", -1) == 22;
            int[] centered = centeredSlots(1, Math.min(7, Math.max(1, keys.size())));
            int index = 0;
            for (String key : keys) {
                int slot = items.getInt(key + ".slot", -1);
                if (legacy || slot < 0 || slot >= rows() * 9 || slot / 9 == lastRow) {
                    slot = index < centered.length ? centered[index] : -1;
                }
                index++;
                if (slot < 0) {
                    continue;
                }
                Material material = Material.matchMaterial(items.getString(key + ".material", "CHEST"));
                if (material == null) {
                    material = Material.CHEST;
                }
                String name = items.getString(key + ".name", "&e" + Text.capitalize(key));
                List<String> lore = new ArrayList<>(items.getStringList(key + ".lore"));
                lore.removeIf(line -> line == null || Text.plain(line).isBlank());
                if (key.equalsIgnoreCase("daily")) {
                    if (dailyAvailable) {
                        lore.add("&aDisponible maintenant !");
                    } else if (module.daily() != null) {
                        lore.add("&7Dans &f" + Text.duration(module.daily().remaining(player)));
                    }
                }
                ItemStack item = dailyAvailable && key.equalsIgnoreCase("daily")
                        ? Items.glowButton(material, name, lore)
                        : Items.button(material, name, lore);
                set(slot, item, event -> open(key));
            }
        } else {
            int[] slots = centeredSlots(1, 2);
            defaultButton(slots[0], Material.CLOCK, "&e&lRécompense quotidienne", "daily", dailyAvailable);
            defaultButton(slots[1], Material.CHEST, "&c&lCalendrier de l'Avent", "calendar", false);
        }

        int[] nav = centeredSlots(lastRow, 2);
        backToMenu(nav[0]);
        closeButton(nav[1]);
    }

    private void defaultButton(int slot, Material material, String name, String key, boolean dailyAvailable) {
        List<String> lore = new ArrayList<>();
        if ("daily".equalsIgnoreCase(key) && module.daily() != null) {
            lore.add(dailyAvailable ? "&aDisponible maintenant !"
                    : "&7Dans &f" + Text.duration(module.daily().remaining(player)));
        }
        set(slot, Items.button(material, name, lore), event -> open(key));
    }

    private void open(String key) {
        Fx.click(player);
        switch (key.toLowerCase()) {
            case "daily" -> module.openDaily(player);
            case "calendar", "calendrier" -> module.openCalendar(player);
            default -> {
            }
        }
    }
}
