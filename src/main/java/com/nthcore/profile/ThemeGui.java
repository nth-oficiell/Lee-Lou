package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** Choix du theme de couleur des interfaces. */
public final class ThemeGui extends Gui {

    public static final String[] IDS = {"bleu", "rouge", "or", "violet"};
    public static final String[] LABELS = {"Bleu", "Rouge", "Or", "Violet"};
    public static final Material[] MATERIALS = {
            Material.LIGHT_BLUE_STAINED_GLASS_PANE,
            Material.RED_STAINED_GLASS_PANE,
            Material.ORANGE_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE
    };

    public ThemeGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    public static boolean valid(String id) {
        if (id == null) {
            return false;
        }
        String clean = id.toLowerCase(Locale.ROOT);
        for (String value : IDS) {
            if (value.equals(clean)) {
                return true;
            }
        }
        return false;
    }

    public static String labelFor(String id) {
        if (id == null) {
            return LABELS[0];
        }
        String clean = id.toLowerCase(Locale.ROOT);
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(clean)) {
                return LABELS[i];
            }
        }
        return LABELS[0];
    }

    public static Material materialFor(String id) {
        String clean = id == null ? "bleu" : id.toLowerCase(Locale.ROOT);
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i].equals(clean)) {
                return MATERIALS[i];
            }
        }
        return MATERIALS[0];
    }

    @Override
    public String title() {
        return "&8» &b&lTheme de l'interface";
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        String current = plugin.prefs().get(player.getUniqueId(), "theme", "bleu").toLowerCase(Locale.ROOT);
        int[] slots = {10, 12, 14, 16};
        for (int i = 0; i < IDS.length; i++) {
            String id = IDS[i];
            String label = LABELS[i];
            boolean selected = id.equals(current);
            set(slots[i], Items.of(MATERIALS[i], (selected ? "&a&l" : "&f&l") + label,
                            List.of("&7Couleur du cadre des interfaces.",
                                    "",
                                    selected ? "&aSelectionne" : "&eClic pour choisir")),
                    event -> {
                        Fx.click(player);
                        plugin.prefs().set(player.getUniqueId(), "theme", id);
                        plugin.msg().send(player, "profile.theme.set", "theme", label);
                        refresh();
                    });
        }
        set(4, Items.button(Material.PAINTING, "&b&lTheme",
                List.of("&7Choisis la couleur du cadre", "&7de tous les menus.")));
        closeButton(22);
    }
}
