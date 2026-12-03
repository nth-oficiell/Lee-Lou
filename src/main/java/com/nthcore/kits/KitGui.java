package com.nthcore.kits;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Menu des kits disponibles. */
public final class KitGui extends Gui {

    private final KitService service;

    public KitGui(NTHCore plugin, KitService service, Player player) {
        super(plugin, player);
        this.service = service;
    }

    @Override
    public String title() {
        return "&8» &b&lKits";
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        frame();
        int index = 0;
        for (KitDef kit : service.all()) {
            int slot = kit.slot() >= 0 ? kit.slot() : 10 + index;
            if (slot >= 45) {
                slot = 10 + (index % 35);
            }
            boolean unlocked = service.unlocked(player, kit);
            long cooldown = service.cooldownLeft(player, kit);
            List<String> lore = new ArrayList<>(Text.color(kit.description()));
            lore.add("");
            if (!unlocked) {
                lore.add("&cKit verrouillé");
            } else if (cooldown > 0) {
                lore.add("&eDisponible dans &f" + Text.duration(cooldown));
            } else {
                lore.add("&aDisponible");
            }
            lore.add("&8» &7Clic pour prévisualiser");
            Material icon = unlocked ? kit.icon() : Material.BARRIER;
            set(slot, Items.of(icon, (unlocked ? "&a&l" : "&7&l") + Text.plain(kit.name()), lore), event -> {
                Fx.click(player);
                new KitPreviewGui(plugin, service, player, kit).open();
            });
            index++;
        }
        closeButton(49);
        backToMenu(45);
    }
}
