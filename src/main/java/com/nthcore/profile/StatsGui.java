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

        // Graphiques : barres proportionnelles pour visualiser les statistiques.
        int maxFight = Math.max(1, Math.max(account.kills, account.deaths));
        set(28, Items.of(Material.DIAMOND_SWORD, "&c&lGraphique combats", List.of(
                "&7Kills  &c" + Text.bar((double) account.kills / maxFight, 20, "&c", "&8")
                        + " &f" + account.kills,
                "&7Morts  &8" + Text.bar((double) account.deaths / maxFight, 20, "&7", "&8")
                        + " &f" + account.deaths,
                "&7Ratio  &e" + String.format(Locale.FRANCE, "%.2f", ratio))));
        set(29, Items.of(Material.DIAMOND_PICKAXE, "&b&lGraphique minage", List.of(
                "&7Blocs mines : &f" + Text.number(account.blocks),
                "&b" + Text.bar(Math.min(1D, account.blocks / 10000D), 20, "&b", "&8"),
                "&7Objectif : &f10 000 blocs")));
        set(30, Items.of(Material.CLOCK, "&7&lGraphique temps de jeu", List.of(
                "&7Temps : &f" + Text.duration(account.playtime * 1000L),
                "&a" + Text.bar(Math.min(1D, account.playtime / 86400D), 20, "&a", "&8"),
                "&7Objectif : &f24h de jeu")));
        set(31, Items.of(Material.EXPERIENCE_BOTTLE, "&b&lGraphique niveau", List.of(
                "&7Niveau : &b" + account.level,
                "&b" + Text.bar(plugin.economy().levelProgressPercent(account) / 100D, 20, "&b", "&8"),
                "&7XP : &f" + Text.number(plugin.economy().xpInCurrentLevel(account))
                        + "&7/&f" + Text.number(plugin.economy().xpRequiredForNextLevel(account)))));
        set(32, Items.of(Material.GOLD_INGOT, "&6&lGraphique richesse", List.of(
                "&7Total : &a" + Text.money(account.balance + account.bank),
                "&6" + Text.bar(Math.min(1D, (account.balance + account.bank) / 1_000_000_000D), 20, "&6", "&8"),
                "&7Objectif : &f10 000 000 $")));

        closeButton(40);
        backButton(36, () -> new ProfileGui(plugin, player, target));
        backToMenu(44);
    }
}
