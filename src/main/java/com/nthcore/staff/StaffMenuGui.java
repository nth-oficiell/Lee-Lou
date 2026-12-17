package com.nthcore.staff;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;

/** Menu staff unique : outils vanilla (gamemode, tp, give) et modération courante. */
public final class StaffMenuGui extends Gui {

    public StaffMenuGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return "&8» &c&lMenu staff";
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        StaffModule module = plugin.modules() == null ? null
                : plugin.modules().get("staff", StaffModule.class);
        boolean vanished = module != null && module.vanish() != null
                && module.vanish().isVanished(player.getUniqueId());
        set(4, Items.of(Material.NETHER_STAR, "&c&lOutils staff", List.of(
                "&7Mode de jeu : &f" + player.getGameMode().name(),
                "&7Vanish : " + (vanished ? "&aactif" : "&7inactif"),
                "&7Les actions sont journalisées par le serveur.")), null);

        set(10, Items.button(Material.GRASS_BLOCK, "&a&lMode de jeu",
                        List.of("&7Mode actuel : &f" + player.getGameMode().name(),
                                "&7Clic pour passer au mode suivant :",
                                "&fSurvie &8→ &fCréatif &8→ &fSpectateur",
                                "", "&eClic pour changer")),
                event -> {
                    Fx.click(player);
                    GameMode next = switch (player.getGameMode()) {
                        case SURVIVAL -> GameMode.CREATIVE;
                        case CREATIVE -> GameMode.SPECTATOR;
                        default -> GameMode.SURVIVAL;
                    };
                    player.setGameMode(next);
                    plugin.msg().sendRaw(player, plugin.msg().prefix() + "&aMode de jeu : &f" + next.name());
                    refresh();
                });
        set(11, Items.button(Material.ENDER_PEARL, "&b&lTéléportation",
                        List.of("&7Se téléporter vers un joueur en ligne.", "", "&eClic pour saisir le nom")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Joueur à rejoindre ?", input -> {
                        Player target = Bukkit.getPlayerExact(input.trim());
                        if (target == null) {
                            plugin.msg().send(player, "general.target-offline");
                            return;
                        }
                        player.teleport(target.getLocation());
                        plugin.msg().sendRaw(player, plugin.msg().prefix() + "&aTéléporté vers &f" + target.getName() + "&a.");
                        Fx.success(player);
                    });
                });
        set(12, Items.button(Material.DIAMOND, "&b&lDonner un objet",
                        List.of("&7Donner un objet vanilla à toi-même.", "&7Exemple : &fDIAMOND 16", "", "&eClic pour saisir")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Objet et quantité ? (ex: DIAMOND 16)", input -> {
                        String[] parts = input.trim().split("\\s+");
                        Material material = Material.matchMaterial(parts[0].toUpperCase(Locale.ROOT));
                        if (material == null || !material.isItem()) {
                            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cObjet introuvable : &f" + parts[0]);
                            return;
                        }
                        int amount = 1;
                        if (parts.length > 1) {
                            try {
                                amount = Math.max(1, Math.min(64, Integer.parseInt(parts[1])));
                            } catch (NumberFormatException e) {
                                plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cQuantité invalide.");
                                return;
                            }
                        }
                        Items.give(player, new ItemStack(material, amount));
                        plugin.msg().sendRaw(player, plugin.msg().prefix() + "&aDonné : &f" + amount + " " + material.name());
                        Fx.success(player);
                    });
                });
        set(13, Items.button(vanished ? Material.LIME_DYE : Material.GRAY_DYE, "&e&lVanish",
                        List.of("&7Invisibilité du staff.", "&7État : " + (vanished ? "&aactif" : "&7inactif"),
                                "", "&eClic pour basculer")),
                event -> {
                    Fx.click(player);
                    if (module != null && module.vanish() != null) {
                        module.vanish().toggle(player);
                    }
                    refresh();
                });
        set(14, Items.button(Material.ICE, "&b&lFreeze",
                        List.of("&7Immobiliser un joueur.", "", "&eClic pour saisir le nom")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Joueur à immobiliser ?", input -> {
                        player.performCommand("freeze " + input.trim());
                    });
                });
        set(15, Items.button(Material.CHEST, "&6&lInventaire",
                        List.of("&7Voir l'inventaire d'un joueur.", "", "&eClic pour saisir le nom")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Inventaire de quel joueur ?", input -> {
                        player.performCommand("invsee " + input.trim());
                    });
                });
        set(16, Items.button(Material.ENDER_CHEST, "&5&lEnderchest",
                        List.of("&7Voir l'enderchest d'un joueur.", "", "&eClic pour saisir le nom")),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Enderchest de quel joueur ?", input -> {
                        player.performCommand("ecsee " + input.trim());
                    });
                });
        closeButton(40);
    }
}
