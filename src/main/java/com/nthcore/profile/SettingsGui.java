package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Prefs;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Parametres personnels du joueur. */
public final class SettingsGui extends Gui {

    private static final String[][] OPTIONS = {
            {"sounds", "Sons des interfaces", "Joue un son a chaque clic."},
            {"notifications", "Notifications", "Messages d'information en jeu."},
            {"actionbar", "Barre d'action", "Informations au-dessus de la hotbar."},
            {"titles", "Titres a l'ecran", "Titres de connexion et de niveau."}
    };

    public SettingsGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return plugin.msg().text("profile.settings.title");
    }

    @Override
    public int rows() {
        return 5;
    }

    @Override
    public void render() {
        frame();
        Prefs prefs = plugin.prefs();
        int slot = 11;
        for (String[] option : OPTIONS) {
            boolean enabled = prefs.enabled(player.getUniqueId(), option[0], true);
            set(slot, Items.of(enabled ? Material.LIME_DYE : Material.GRAY_DYE,
                            "&f&l" + option[1],
                            List.of(
                                    "&7" + option[2],
                                    "",
                                    "&7Etat : " + (enabled ? "&aActive" : "&cDesactive"),
                                    "",
                                    "&eClic pour basculer")),
                    event -> {
                        boolean newValue = prefs.toggle(player.getUniqueId(), option[0], true);
                        Fx.click(player);
                        plugin.msg().send(player, "profile.settings.toggled",
                                "setting", option[1],
                                "state", newValue ? "&aActive" : "&cDesactive");
                        refresh();
                    });
            slot += 2;
        }
        set(22, Items.button(Material.PAPER, "&b&lPreferences",
                List.of("&7Tes choix sont sauvegardes", "&7et restent apres reconnexion.")));
        closeButton(40);
        backButton(36, () -> new ProfileGui(plugin, player, player.getUniqueId()));
        backToMenu(44);
    }
}
