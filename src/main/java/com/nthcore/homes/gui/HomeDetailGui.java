package com.nthcore.homes.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import com.nthcore.homes.HomesModule;
import com.nthcore.model.Home;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Fiche d'un home : teleportation, suppression confirmee. */
public final class HomeDetailGui extends Gui {

    private final Home home;
    private final HomesModule module;

    public HomeDetailGui(NTHCore plugin, Player player, Home home, HomesModule module) {
        super(plugin, player);
        this.home = home;
        this.module = module;
    }

    @Override
    public String title() {
        return "&8» &b&lHome &8• &f" + home.name();
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        int[] content = centeredSlots(1, 3);
        set(content[0], Items.of(home.iconMaterial(), "&b&l" + home.name(), List.of(
                "&7Monde : &f" + home.world(),
                "&7Coordonnees : &f" + home.prettyCoords(),
                "&7Yaw : &f" + Math.round(home.yaw()) + "°")));
        set(content[1], Items.button(Material.ENDER_PEARL, "&a&lSe teleporter",
                        List.of("&7Rejoindre ce home.")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    module.teleportHome(player, home);
                });
        set(content[2], Items.button(Material.TNT, "&c&lSupprimer",
                        List.of("&7Supprimer definitivement ce home.")),
                event -> {
                    Fx.click(player);
                    new ConfirmGui(plugin, player,
                            "Supprimer le home " + home.name() + " ?",
                            List.of("&7Action irreversible.",
                                    "&7Coordonnees : &f" + home.prettyCoords()),
                            () -> module.deleteHome(player, home),
                            () -> new HomesGui(plugin, player, module)).open();
                });

        int[] footer = centeredSlots(2, 2);
        backButton(footer[0], () -> new HomesGui(plugin, player, module));
        set(footer[1], Items.button(Material.BOOK, "&7&lInfos",
                List.of("&7/sethome <nom> &7pour deplacer.",
                        "&7/delhome <nom> &7pour supprimer.")));
    }
}
