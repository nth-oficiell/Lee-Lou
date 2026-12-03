package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Statistiques detaillees. */
public final class StatsGui extends Gui {

    private final UUID target;

    public StatsGui(NTHCore plugin, Player player, UUID target) {
        super(plugin, player);
        this.target = target;
    }

    @Override
    public String title() {
        return "&8» &c&lStatistiques";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        Account account = plugin.accounts().get(target);
        String name = account.name == null || account.name.isBlank() ? "?" : account.name;
        double ratio = account.deaths <= 0 ? account.kills : (double) account.kills / (double) account.deaths;

        set(11, Items.of(Material.IRON_SWORD, "&c&lKills", List.of(
                "&7Total : &c" + account.kills,
                "&8Victoires en PvP")));
        set(12, Items.of(Material.SKELETON_SKULL, "&8&lMorts", List.of(
                "&7Total : &8" + account.deaths)));
        set(13, Items.of(Material.COMPARATOR, "&e&lRatio K/D", List.of(
                "&7Ratio : &e" + String.format(Locale.FRANCE, "%.2f", ratio))));
        set(14, Items.of(Material.DIAMOND_PICKAXE, "&b&lBlocs mines", List.of(
                "&7Total : &f" + Text.number(account.blocks))));
        set(15, Items.of(Material.CLOCK, "&7&lTemps de jeu", List.of(
                "&7Total : &f" + Text.duration(account.playtime * 1000L))));
        set(16, Items.of(Material.GOLD_INGOT, "&6&lArgent gagne", List.of(
                "&7Total : &a" + Text.money(account.earned))));
        set(21, Items.of(Material.EXPERIENCE_BOTTLE, "&b&lProgression", List.of(
                "&7Niveau : &b" + account.level,
                "&7XP : &f" + Text.number(account.xp),
                "&7Joueur : &f" + name)));
        set(22, Items.head(target, "&b&l" + name, List.of(
                "&8Statistiques du joueur",
                "&7Kills : &c" + account.kills + " &8| &7Morts : &8" + account.deaths,
                "&7Ratio : &e" + String.format(Locale.FRANCE, "%.2f", ratio))));

        closeButton(40);
        backButton(36, () -> new ProfileGui(plugin, player, target));
        backToMenu(44);
    }
}
