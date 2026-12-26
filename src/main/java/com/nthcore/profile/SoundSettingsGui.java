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
        int kinds = Math.min(Fx.kindCount(), 3);
        int[] slots = centeredSlots(1, kinds);
        for (int kind = 0; kind < kinds; kind++) {
            int finalKind = kind;
            int selected = Fx.selectedIndex(player, kind);
            int count = Fx.optionCount(kind);
            set(slots[kind], Items.of(Material.NOTE_BLOCK, "&f&l" + Fx.kindLabel(kind),
                            List.of("&7Son : &e" + Fx.optionLabel(kind, selected),
                                    "&7Choix : &f" + count)),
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
                List.of("&7Sons de clic, d'erreur et de succes.")));
        int[] footer = centeredSlots(2, 3);
        backButton(footer[0], () -> new SettingsGui(plugin, player));
        set(footer[1], Items.button(Material.RED_DYE, "&c&lDesactiver tous les sons", List.of()),
                event -> {
                    boolean newValue = plugin.prefs().toggle(player.getUniqueId(), "sounds", true);
                    plugin.msg().send(player, "profile.settings.toggled",
                            "setting", "Sons des interfaces",
                            "state", newValue ? "&aActive" : "&cDesactive");
                    refresh();
                });
        closeButton(footer[2]);
    }
}
