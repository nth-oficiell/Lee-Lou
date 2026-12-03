package com.nthcore.rewards.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.rewards.DailyService;
import com.nthcore.rewards.RewardsModule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Interface de la récompense quotidienne. */
public final class DailyGui extends Gui {

    private final RewardsModule module;

    public DailyGui(NTHCore plugin, RewardsModule module, Player player) {
        super(plugin, player);
        this.module = module;
    }

    @Override
    public String title() {
        return "&8» &6&lRécompense quotidienne";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        DailyService daily = module.daily();
        if (daily == null) {
            closeButton(22);
            return;
        }
        long remaining = daily.remaining(player);
        boolean available = remaining <= 0;
        int currentStreak = plugin.progress().daily(player.getUniqueId()).streak();
        int nextStreak = daily.nextStreak(player);
        int bonus = daily.bonusPercent(nextStreak);
        long amount = daily.amountFor(nextStreak);
        long xp = Math.max(0, plugin.cfg().rewards().integer("daily.xp", 50));
        List<ItemStack> items = daily.items();

        List<String> headLore = new ArrayList<>();
        headLore.add("&8Série de connexions");
        headLore.add("");
        headLore.add("&7Série actuelle : &f" + currentStreak + " jour(s)");
        headLore.add("&7Prochaine série : &e" + nextStreak + " jour(s)");
        headLore.add("&7Bonus de série : &e+" + bonus + "%");
        headLore.add("");
        headLore.add(available ? "&aRécompense disponible !" : "&cDéjà récupérée");
        if (!available) {
            headLore.add("&7Reviens dans &f" + Text.duration(remaining));
        }
        set(13, Items.head(player.getUniqueId(), "&6&l" + player.getName(), headLore));

        List<String> rewardLore = new ArrayList<>();
        rewardLore.add("&8Contenu de la récompense");
        rewardLore.add("");
        rewardLore.add("&7Argent : &e" + Text.money(amount));
        rewardLore.add("&7Expérience : &b" + xp + " XP");
        if (!items.isEmpty()) {
            rewardLore.add("&7Objets :");
            for (ItemStack item : items) {
                rewardLore.add("&8• &f" + item.getAmount() + "x " + Items.displayName(item));
            }
        }
        rewardLore.add("");
        rewardLore.add("&8Les séries augmentent le bonus.");
        set(21, Items.button(Material.CHEST, "&e&lContenu", rewardLore));

        if (available) {
            set(23, Items.glowButton(Material.LIME_CONCRETE, "&a&lRéclamer",
                            List.of("&7Récupérer ta récompense du jour.",
                                    "",
                                    "&eClic pour réclamer")),
                    event -> {
                        Fx.click(player);
                        if (daily.claim(player)) {
                            refresh();
                        } else {
                            Fx.error(player);
                        }
                    });
        } else {
            set(23, Items.button(Material.CLOCK, "&c&lDéjà récupérée",
                            List.of("&7Prochaine récompense dans :",
                                    "&f" + Text.duration(remaining),
                                    "",
                                    "&8Reviens plus tard.")));
        }

        set(31, Items.button(Material.EXPERIENCE_BOTTLE, "&b&lProgression",
                        List.of("&7Série actuelle : &f" + currentStreak,
                                "&7Série suivante : &e" + nextStreak,
                                "&7Bonus : &e+" + bonus + "%")));

        backButton(36, () -> new RewardsMenuGui(plugin, module, player));
        closeButton(40);
    }
}
