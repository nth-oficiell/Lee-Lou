package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Choix des sons de clic, d'erreur et de succes des interfaces. */
public final class SoundSettingsGui extends Gui {

    public SoundSettingsGui(NTHCore plugin, Player player) {
        super(plugin, player);
    }

    @Override
    public String title() {
        return "&8» &b&lSons des interfaces";
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        int[] slots = {11, 13, 15};
        for (int kind = 0; kind < Fx.kindCount() && kind < slots.length; kind++) {
            int finalKind = kind;
            int selected = Fx.selectedIndex(player, kind);
            int count = Fx.optionCount(kind);
            set(slots[kind], Items.of(Material.NOTE_BLOCK, "&f&l" + Fx.kindLabel(kind),
                            List.of("&7Son actuel : &e" + Fx.optionLabel(kind, selected),
                                    "&7Choix : &f" + count,
                                    "",
                                    "&eClic pour essayer le suivant")),
                    event -> {
                        int next = (Fx.selectedIndex(player, finalKind) + 1) % Fx.optionCount(finalKind);
                        Fx.select(player, finalKind, next);
                        Fx.play(player, Fx.option(finalKind, next), 0.7F, 1.2F);
                        plugin.msg().send(player, "profile.sounds.selected",
                                "kind", Fx.kindLabel(finalKind), "sound", Fx.optionLabel(finalKind, next));
                        refresh();
                    });
        }
        set(4, Items.button(Material.JUKEBOX, "&b&lSons des interfaces",
                List.of("&7Personnalise les sons de clic,", "&7d'erreur et de succes.")));
        set(22, Items.button(Material.RED_DYE, "&c&lDesactiver tous les sons",
                        List.of("&7Bascule les sons des interfaces.", "", "&eClic pour basculer")),
                event -> {
                    boolean newValue = plugin.prefs().toggle(player.getUniqueId(), "sounds", true);
                    plugin.msg().send(player, "profile.settings.toggled",
                            "setting", "Sons des interfaces",
                            "state", newValue ? "&aActive" : "&cDesactive");
                    refresh();
                });
        backButton(20, () -> new SettingsGui(plugin, player));
        closeButton(24);
    }
}
