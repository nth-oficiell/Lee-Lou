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
        return 4;
    }

    @Override
    public void render() {
        frame();
        Prefs prefs = plugin.prefs();
        int[] slots = centeredSlots(1, OPTIONS.length);
        for (int i = 0; i < OPTIONS.length; i++) {
            String[] option = OPTIONS[i];
            boolean enabled = prefs.enabled(player.getUniqueId(), option[0], true);
            set(slots[i], Items.of(enabled ? Material.LIME_DYE : Material.GRAY_DYE,
                            "&f&l" + option[1],
                            List.of(
                                    "&7" + option[2],
                                    "&7Etat : " + (enabled ? "&aActive" : "&cDesactive"))),
                    event -> {
                        boolean newValue = prefs.toggle(player.getUniqueId(), option[0], true);
                        Fx.click(player);
                        plugin.msg().send(player, "profile.settings.toggled",
                                "setting", option[1],
                                "state", newValue ? "&aActive" : "&cDesactive");
                        refresh();
                    });
        }
        set(4, Items.of(Material.COMPARATOR, "&b&lPreferences"));
        int[] footer = centeredSlots(3, 3);
        backButton(footer[0], () -> new ProfileGui(plugin, player, player.getUniqueId()));
        closeButton(footer[1]);
        backToMenu(footer[2]);
    }
}
