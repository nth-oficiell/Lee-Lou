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

/** Interface de la récompense quotidienne, compacte (4 lignes, contenu centre). */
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
        return 4;
    }

    @Override
    public void render() {
        frame();
        DailyService daily = module.daily();
        if (daily == null) {
            closeButton(centeredSlots(rows() - 1, 1)[0]);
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

        // Ligne 1 : tete du joueur (serie et disponibilite).
        List<String> headLore = new ArrayList<>();
        headLore.add("&7Série : &f" + currentStreak + " &8→ &e" + nextStreak + " jour(s)");
        headLore.add("&7Bonus : &e+" + bonus + "%");
        if (available) {
            headLore.add("&aRécompense disponible !");
        } else {
            headLore.add("&cDéjà récupérée &8• &7dans &f" + Text.duration(remaining));
        }
        set(13, Items.head(player.getUniqueId(), "&6&l" + player.getName(), headLore));

        // Ligne 2 : contenu, recompense, progression (3 boutons centres).
        int[] actions = centeredSlots(2, 3);

        List<String> rewardLore = new ArrayList<>();
        rewardLore.add("&7Argent : &e" + Text.money(amount));
        rewardLore.add("&7Expérience : &b" + xp + " XP");
        if (!items.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (ItemStack item : items) {
                names.add("&f" + item.getAmount() + "x " + Items.displayName(item));
            }
            rewardLore.add("&7Objets : " + String.join("&7, ", names));
        }
        set(actions[0], Items.button(Material.CHEST, "&e&lContenu", rewardLore));

        if (available) {
            set(actions[1], Items.glowButton(Material.LIME_CONCRETE, "&a&lRéclamer", List.of()),
                    event -> {
                        Fx.click(player);
                        if (daily.claim(player)) {
                            refresh();
                        } else {
                            Fx.error(player);
                        }
                    });
        } else {
            set(actions[1], Items.button(Material.CLOCK, "&c&lDéjà récupérée",
                    List.of("&7Dans &f" + Text.duration(remaining))));
        }

        set(actions[2], Items.button(Material.EXPERIENCE_BOTTLE, "&b&lProgression",
                List.of("&7Série : &f" + currentStreak + " &8→ &e" + nextStreak,
                        "&7Bonus : &e+" + bonus + "%")));

        // Ligne 3 : navigation.
        int[] nav = centeredSlots(rows() - 1, 2);
        backButton(nav[0], () -> new RewardsMenuGui(plugin, module, player));
        closeButton(nav[1]);
    }
}
