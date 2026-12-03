package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.model.Account;
import com.nthcore.profile.command.SettingsCommand;
import com.nthcore.profile.command.TagsCommand;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
        return 5;
    }

    @Override
    public void render() {
        frame();
        Account account = plugin.accounts().get(target);
        String name = account.name == null || account.name.isBlank() ? target.toString().substring(0, 8) : account.name;
        List<String> lore = new ArrayList<>();
        lore.add("&8Profil du joueur");
        lore.add("");
        lore.add("&7Titre : " + (account.tag == null ? "&8aucun" : "&f" + account.tag));
        lore.add("&7Niveau : &b" + account.level + " &8(" + Text.number(account.xp) + " XP)");
        lore.add("&7Especes : &a" + Text.money(account.balance));
        lore.add("&7Banque : &6" + Text.money(account.bank));
        lore.add("&7Total : &e" + Text.money(account.balance + account.bank));
        lore.add("");
        lore.add("&7Temps de jeu : &f" + Text.duration(playtime() * 1000L));
        lore.add("&7Kills : &c" + account.kills + " &8| &7Morts : &8" + account.deaths);
        lore.add("&7Blocs mines : &f" + Text.number(account.blocks));
        lore.add("&7Argent gagne : &a" + Text.money(account.earned));
        lore.add("");
        lore.add("&8NTHCore • Profil");
        set(13, Items.head(target, "&b&l" + name, lore));

        set(20, Items.button(Material.DIAMOND_SWORD, "&c&lStatistiques",
                        List.of("&7Voir les statistiques detaillees.", "", "&eClic pour ouvrir")),
                event -> new StatsGui(plugin, player, target).open());

        set(22, Items.button(Material.GOLD_INGOT, "&6&lClassements",
                        List.of("&7Richesse, kills, temps de jeu.", "", "&eClic pour ouvrir")),
                event -> new LeaderboardGui(plugin, player, "richesse").open());

        if (target.equals(player.getUniqueId())) {
            set(24, Items.button(Material.NAME_TAG, "&d&lTitres",
                            List.of("&7Choisir un titre devant ton pseudo.", "", "&eClic pour ouvrir")),
                    event -> new TagsGui(plugin, player).open());
            set(30, Items.button(Material.COMPARATOR, "&7&lParametres",
                            List.of("&7Sons, notifications, interface.", "", "&eClic pour ouvrir")),
                    event -> new SettingsGui(plugin, player).open());
        }
        set(32, Items.button(Material.BOOK, "&b&lTemps de jeu",
                        List.of("&7Temps total : &f" + Text.duration(playtime() * 1000L))));
        closeButton(40);
        backToMenu(36);
    }

    private long playtime() {
        Account account = plugin.accounts().get(target);
        return account.playtime;
    }
}
