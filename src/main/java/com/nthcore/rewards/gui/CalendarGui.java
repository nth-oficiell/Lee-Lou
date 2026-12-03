package com.nthcore.rewards.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.rewards.CalendarService;
import com.nthcore.rewards.RewardsModule;
import com.nthcore.rewards.gui.RewardsMenuGui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Calendrier de l'Avent : 24 cases réparties sur trois lignes. */
public final class CalendarGui extends Gui {

    private static final List<Integer> SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16, 17,
            19, 20, 21, 22, 23, 24, 25, 26,
            28, 29, 30, 31, 32, 33, 34, 35);

    private final RewardsModule module;

    public CalendarGui(NTHCore plugin, RewardsModule module, Player player) {
        super(plugin, player);
        this.module = module;
    }

    @Override
    public String title() {
        return "&8» &c&lCalendrier de l'Avent";
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        CalendarService calendar = module.calendar();
        if (calendar == null) {
            closeButton(22);
            return;
        }
        Set<Integer> claimed = calendar.claimed(player.getUniqueId());
        int unlocked = calendar.unlockedDay();
        for (int day = 1; day <= 24; day++) {
            final int caseDay = day;
            int slot = SLOTS.get(day - 1);
            CalendarService.DayReward reward = calendar.reward(day);
            boolean isClaimed = claimed.contains(day);
            boolean isLocked = day > unlocked;
            Material material = isClaimed ? Material.LIME_STAINED_GLASS_PANE
                    : isLocked ? Material.GRAY_STAINED_GLASS_PANE
                    : calendar.isSpecial(day) ? Material.NETHER_STAR : Material.CHEST;
            String name = isClaimed ? "&a&lCase " + day + " &7(récupérée)"
                    : isLocked ? "&8&lCase " + day + " &7(verrouillée)"
                    : "&e&lCase " + day;
            List<String> lore = new ArrayList<>();
            lore.add("&8Jour " + day + " de décembre");
            lore.add("");
            if (reward != null) {
                lore.addAll(describe(reward));
            } else {
                lore.add("&7Récompense surprise.");
            }
            lore.add("");
            if (isClaimed) {
                lore.add("&7Déjà récupérée.");
            } else if (isLocked) {
                lore.add("&cDisponible le &f" + day + " décembre&c.");
            } else {
                lore.add("&aClique pour récupérer !");
            }
            ItemStack item = isClaimed
                    ? Items.button(material, name, lore)
                    : isLocked ? Items.button(material, name, lore) : Items.glowButton(material, name, lore);
            set(slot, item, event -> {
                Fx.click(player);
                if (calendar.claim(player, caseDay)) {
                    refresh();
                }
            });
        }

        int total = calendar.claimedCount(player.getUniqueId());
        set(49, Items.button(Material.BOOK, "&e&lProgression",
                List.of("&7Cases récupérées : &f" + total + "&7/&f24",
                        "&7Cases ouvertes : &f" + unlocked + "&7/&f24",
                        "",
                        calendar.testMode()
                                ? "&eMode test : jour &f" + calendar.testDay()
                                : "&7Calendrier de décembre.")));
        backButton(45, () -> new RewardsMenuGui(plugin, module, player));
        closeButton(53);
    }

    private List<String> describe(CalendarService.DayReward reward) {
        List<String> lore = new ArrayList<>();
        if (reward.money() > 0) {
            lore.add("&7Argent : &e" + Text.money(reward.money()));
        }
        if (reward.xp() > 0) {
            lore.add("&7Expérience : &b" + reward.xp() + " XP");
        }
        if (!reward.items().isEmpty()) {
            lore.add("&7Objets :");
            for (ItemStack item : reward.items()) {
                lore.add("&8• &f" + item.getAmount() + "x " + Items.displayName(item));
            }
        }
        if (reward.special()) {
            lore.add("&6&lRécompense spéciale !");
        }
        return lore;
    }
}
