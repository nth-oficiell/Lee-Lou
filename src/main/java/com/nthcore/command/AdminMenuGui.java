package com.nthcore.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Menu d'administration /nthcore menu : acces rapide aux outils admin. */
public final class AdminMenuGui extends Gui {

    public AdminMenuGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return "&8» &c&lAdministration NTHCore";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.NETHER_STAR, "&c&lAdministration", List.of(
                "&7Outils rapides pour gerer le serveur.",
                "&7Maintenance : " + (plugin.cfg().main().bool("maintenance.enabled", false)
                        ? "&cactive" : "&ainactive"))));

        command(10, Material.REDSTONE, "&a&lRecharger NTHCore",
                List.of("&7Recharge la configuration et les modules."), "nthcore reload");
        command(11, Material.BOOK, "&b&lModules",
                List.of("&7Affiche l'etat de tous les modules."), "nthcore modules");
        command(12, Material.NAME_TAG, "&d&lEditeur de roles",
                List.of("&7Gerer les roles, prefixes et permissions."), "role gui");
        command(13, Material.CHEST, "&6&lEditeur de boutique",
                List.of("&7Modifier les prix d'achat et de vente."), "shop admin");
        command(14, Material.ENDER_CHEST, "&a&lKits",
                List.of("&7Ouvrir les kits.", "&7Edition : &f/kit edit <kit>"), "kit");
        command(15, Material.AMETHYST_SHARD, "&b&lShards",
                List.of("&7Ouvrir la boutique de shards."), "shards");
        command(16, Material.BEACON, "&e&lBoost",
                List.of("&7Voir les boosts actifs."), "boosty info");
        command(17, Material.BOOKSHELF, "&6&lStats du serveur",
                List.of("&7Joueurs, economie, ventes et BedWars."), "stats-serveur");

        set(20, Items.button(Material.PAPER, "&e&lAnnonce",
                        List.of("&7Envoyer une annonce a tout le serveur.",
                                "&7Format : &fTitre | message &7ou &fmessage&7.", "",
                                "&eClic pour saisir le message")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Annonce (Titre | message, ou message) ?", input -> {
                        String trimmed = input.trim();
                        if (trimmed.contains("|")) {
                            player.performCommand("annonce titre " + trimmed);
                        } else {
                            player.performCommand("annonce " + trimmed);
                        }
                        new AdminMenuGui(plugin, player).open();
                    });
                });
        set(21, Items.button(Material.REDSTONE_TORCH, "&c&lMaintenance",
                        List.of("&7Basculer le mode maintenance.",
                                "&7Etat : " + (plugin.cfg().main().bool("maintenance.enabled", false)
                                        ? "&cactive" : "&ainactive"),
                                "", "&eClic pour basculer")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.later(() -> {
                        player.performCommand("maintenance toggle");
                        new AdminMenuGui(plugin, player).open();
                    }, 1L);
                });
        set(22, Items.button(Material.WRITABLE_BOOK, "&6&lMessage de maintenance",
                        List.of("&7Modifier le message affiche aux joueurs",
                                "&7pendant la maintenance.", "", "&eClic pour saisir")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Message de maintenance ?", input -> {
                        player.performCommand("maintenance message " + input);
                        new AdminMenuGui(plugin, player).open();
                    });
                });
        command(23, Material.IRON_CHESTPLATE, "&c&lMenu staff",
                List.of("&7Gamemode, tp, give, vanish, freeze, invsee."), "staffmenu");
        command(24, Material.COMPARATOR, "&7&lParametres",
                List.of("&7Ouvrir les parametres joueur."), "settings");

        closeButton(40);
    }

    private void command(int slot, Material material, String name, List<String> lore, String command) {
        set(slot, Items.button(material, name, lore), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.later(() -> player.performCommand(command), 1L);
        });
    }
}
