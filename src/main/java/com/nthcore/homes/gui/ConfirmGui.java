package com.nthcore.homes.gui;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Supplier;

/** Confirmation generique pour les actions sensibles. */
public final class ConfirmGui extends Gui {

    private final String heading;
    private final List<String> description;
    private final Runnable onConfirm;
    private final Supplier<Gui> onCancel;

    public ConfirmGui(NTHCore plugin, Player player, String heading, List<String> description,
                      Runnable onConfirm, Supplier<Gui> onCancel) {
        super(plugin, player);
        this.heading = heading;
        this.description = description;
        this.onConfirm = onConfirm;
        this.onCancel = onCancel;
    }

    @Override
    public String title() {
        return "&8» &c&lConfirmation";
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        int[] content = centeredSlots(1, 3);
        set(content[0], Items.button(Material.LIME_DYE, "&a&lConfirmer", List.of()),
                event -> {
                    Fx.click(player);
                    player.closeInventory();
                    plugin.later(onConfirm, 1L);
                });
        set(content[1], Items.of(Material.PAPER, "&e&l" + heading, description));
        set(content[2], Items.button(Material.RED_DYE, "&c&lAnnuler", List.of()),
                event -> {
                    Fx.click(player);
                    Gui back = onCancel == null ? null : onCancel.get();
                    if (back != null) {
                        back.open();
                    } else {
                        player.closeInventory();
                    }
                });
        closeButton(22);
    }
}
