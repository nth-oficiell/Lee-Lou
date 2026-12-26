package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.model.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

/** Profil graphique d'un joueur. */
public final class ProfileGui extends Gui {

    private final UUID target;

    public ProfileGui(NTHCore plugin, Player player, UUID target) {
        super(plugin, player);
        this.target = target;
    }

    @Override
    public String title() {
        return plugin.msg().text("profile.title", "player", plugin.accounts().nameOf(target) == null
                ? "?" : plugin.accounts().nameOf(target));
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        Account account = plugin.accounts().get(target);
        String name = account.name == null || account.name.isBlank() ? target.toString().substring(0, 8) : account.name;
        List<String> lore = List.of(
                "&7Titre : " + (account.tag == null ? "&8aucun" : "&f" + account.tag) + " &8• &7Niveau : &b" + account.level,
                "&7Especes : &a" + Text.money(account.balance) + " &8• &7Banque : &6" + Text.money(account.bank),
                "&7Temps de jeu : &f" + Text.duration(playtime() * 1000L),
                "&7Kills : &c" + account.kills + " &8• &7Morts : &8" + account.deaths,
                "&7Blocs mines : &f" + Text.number(account.blocks) + " &8• &7Gagne : &a" + Text.money(account.earned));

        int[] top = centeredSlots(1, 3);
        set(top[0], Items.head(target, "&b&l" + name, lore));
        set(top[1], Items.of(Material.DIAMOND_SWORD, "&c&lStatistiques"),
                event -> new StatsGui(plugin, player, target).open());
        set(top[2], Items.of(Material.GOLD_INGOT, "&6&lClassements"),
                event -> new LeaderboardGui(plugin, player, "richesse").open());

        if (target.equals(player.getUniqueId())) {
            int[] second = centeredSlots(2, 3);
            set(second[0], Items.of(Material.NAME_TAG, "&d&lTitres"),
                    event -> new TagsGui(plugin, player).open());
            set(second[1], Items.of(Material.COMPARATOR, "&7&lParametres"),
                    event -> new SettingsGui(plugin, player).open());
            set(second[2], Items.of(Material.BOOK, "&b&lTemps de jeu",
                    List.of("&7Total : &f" + Text.duration(playtime() * 1000L))));
        } else {
            set(22, Items.of(Material.BOOK, "&b&lTemps de jeu",
                    List.of("&7Total : &f" + Text.duration(playtime() * 1000L))));
        }
        int[] footer = centeredSlots(3, 2);
        backToMenu(footer[0]);
        closeButton(footer[1]);
    }

    private long playtime() {
        Account account = plugin.accounts().get(target);
        return account.playtime;
    }
}
