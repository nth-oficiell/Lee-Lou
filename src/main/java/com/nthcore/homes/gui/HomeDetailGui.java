package com.nthcore.homes.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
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
        set(11, Items.of(home.iconMaterial(), "&b&l" + home.name(), List.of(
                "&8Home personnel",
                "",
                "&7Monde : &f" + home.world(),
                "&7Coordonnees : &f" + home.prettyCoords(),
                "&7Orientation : &fyaw " + Math.round(home.yaw()) + "°")));
        set(13, Items.button(Material.ENDER_PEARL, "&a&lSe teleporter",
                        List.of("&7Rejoindre ce home.", "", "&aClic pour partir")),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    module.teleportHome(player, home);
                });
        set(15, Items.button(Material.TNT, "&c&lSupprimer",
                        List.of("&7Supprimer definitivement ce home.",
                                "&8Une confirmation est demandee.")),
                event -> {
                    Fx.click(player);
                    new ConfirmGui(plugin, player,
                            "Supprimer le home " + home.name() + " ?",
                            List.of("&7Cette action est irreversible.",
                                    "&7Coordonnees : &f" + home.prettyCoords()),
                            () -> module.deleteHome(player, home),
                            () -> new HomesGui(plugin, player, module)).open();
                });
        backButton(22, () -> new HomesGui(plugin, player, module));
        set(26, Items.button(Material.BOOK, "&7&lInfos",
                List.of("&7Utilise &f/sethome <nom> &7pour deplacer ce home.",
                        "&7Utilise &f/delhome <nom> &7pour le supprimer.")));
    }
}
