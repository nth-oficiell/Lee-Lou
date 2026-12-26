package com.churos.command;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Items;
import com.churos.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Menu d'administration /churos menu : acces rapide aux outils admin. */
public final class AdminMenuGui extends Gui {

    public AdminMenuGui(ChurosSMP plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return "&8» &c&lAdministration CHUROS SMP";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        boolean maintenance = plugin.cfg().main().bool("maintenance.enabled", false);
        set(4, Items.of(Material.NETHER_STAR, "&c&lAdministration",
                List.of("&7Maintenance : " + (maintenance ? "&cactive" : "&ainactive"))));

        int[] top = centeredSlots(1, 7);
        command(top[0], Material.REDSTONE, "&a&lRecharger CHUROS SMP", List.of(), "churos reload");
        command(top[1], Material.BOOK, "&b&lModules", List.of(), "churos modules");
        command(top[2], Material.NAME_TAG, "&d&lEditeur de roles", List.of(), "role gui");
        command(top[3], Material.CHEST, "&6&lEditeur de boutique", List.of(), "shop admin");
        command(top[4], Material.ENDER_CHEST, "&a&lKits", List.of("&7Edition : &f/kit edit <kit>"), "kit");
        command(top[5], Material.AMETHYST_SHARD, "&b&lShards", List.of(), "shards");
        command(top[6], Material.BEACON, "&e&lBoost", List.of(), "boosty info");

        int[] bottom = centeredSlots(2, 6);
        command(bottom[0], Material.BOOKSHELF, "&6&lStats du serveur", List.of(), "stats-serveur");
        set(bottom[1], Items.button(Material.PAPER, "&e&lAnnonce",
                        List.of("&7Format : &fTitre | message")),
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
        set(bottom[2], Items.button(Material.REDSTONE_TORCH, "&c&lMaintenance",
                        List.of("&7Etat : " + (maintenance ? "&cactive" : "&ainactive"))),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.later(() -> {
                        player.performCommand("maintenance toggle");
                        new AdminMenuGui(plugin, player).open();
                    }, 1L);
                });
        set(bottom[3], Items.button(Material.WRITABLE_BOOK, "&6&lMessage de maintenance", List.of()),
                event -> {
                    Fx.click(player);
                    plugin.input().ask(player, "Message de maintenance ?", input -> {
                        player.performCommand("maintenance message " + input);
                        new AdminMenuGui(plugin, player).open();
                    });
                });
        command(bottom[4], Material.IRON_CHESTPLATE, "&c&lMenu staff", List.of(), "staffmenu");
        command(bottom[5], Material.COMPARATOR, "&7&lParametres", List.of(), "settings");

        closeButton(31);
    }

    private void command(int slot, Material material, String name, List<String> lore, String command) {
        set(slot, Items.button(material, name, lore), event -> {
            Fx.click(player);
            player.closeInventory();
            plugin.later(() -> player.performCommand(command), 1L);
        });
    }
}
