package com.nthcore.rewards.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.rewards.CalendarService;
import com.nthcore.rewards.RewardsModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Calendrier de l'Avent compact : 24 cases sur quatre rangees centrees de six. */
public final class CalendarGui extends Gui {

    /** 24 cases : 4 rangees de 6, centrees dans les colonnes 1 a 6. */
    private static final int[] SLOTS = buildSlots();

    private final RewardsModule module;

    public CalendarGui(NTHCore plugin, RewardsModule module, Player player) {
        super(plugin, player);
        this.module = module;
    }

    private static int[] buildSlots() {
        int[] slots = new int[24];
        int index = 0;
        for (int row = 0; row < 4; row++) {
            for (int slot : centeredSlots(row, 6)) {
                slots[index++] = slot;
            }
        }
        return slots;
    }

    @Override
    public String title() {
        return "&8» &c&lCalendrier de l'Avent";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        CalendarService calendar = module.calendar();
        if (calendar == null) {
            closeButton(centeredSlots(rows() - 1, 1)[0]);
            return;
        }
        Set<Integer> claimed = calendar.claimed(player.getUniqueId());
        int unlocked = calendar.unlockedDay();
        for (int day = 1; day <= 24; day++) {
            final int caseDay = day;
            int slot = SLOTS[day - 1];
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
            if (reward != null) {
                lore.addAll(describe(reward));
            } else {
                lore.add("&7Récompense surprise.");
            }
            if (isLocked) {
                lore.add("&cDisponible le &f" + day + " décembre");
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

        // Ligne 4 : progression, retour, fermer (centres).
        int[] footer = centeredSlots(rows() - 1, 3);
        int total = calendar.claimedCount(player.getUniqueId());
        List<String> progressLore = new ArrayList<>();
        progressLore.add("&7Cases : &f" + total + "&7/&f24 &8• &7Ouvertes : &f" + unlocked + "&7/&f24");
        if (calendar.testMode()) {
            progressLore.add("&eMode test : jour &f" + calendar.testDay());
        }
        set(footer[0], Items.button(Material.BOOK, "&e&lProgression", progressLore));
        backButton(footer[1], () -> new RewardsMenuGui(plugin, module, player));
        closeButton(footer[2]);
    }

    private List<String> describe(CalendarService.DayReward reward) {
        List<String> lore = new ArrayList<>();
        if (reward.money() > 0 && reward.xp() > 0) {
            lore.add("&7Argent : &e" + Text.money(reward.money()) + " &8• &b" + reward.xp() + " XP");
        } else if (reward.money() > 0) {
            lore.add("&7Argent : &e" + Text.money(reward.money()));
        } else if (reward.xp() > 0) {
            lore.add("&7XP : &b" + reward.xp() + " XP");
        }
        if (!reward.items().isEmpty()) {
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
