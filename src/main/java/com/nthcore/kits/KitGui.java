package com.nthcore.kits;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Menu des kits disponibles : 5 lignes, kits sur les lignes 1 a 3 (7 par
 * ligne, centres). Les slots configures sont respectes s'ils tiennent tous
 * dans la zone de contenu ; sinon les kits sont regroupes sur des rangees
 * centrees, dans l'ordre de leur slot.
 */
public final class KitGui extends Gui {

    private static final int PER_ROW = 7;
    private static final int CONTENT_ROWS = 3;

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
        return CONTENT_ROWS + 2;
    }

    @Override
    public void render() {
        frame();
        List<KitDef> kits = service.all();
        int capacity = CONTENT_ROWS * PER_ROW;
        if (kits.size() <= capacity && fitsContentArea(kits)) {
            for (KitDef kit : kits) {
                place(kit.slot(), kit);
            }
        } else {
            int limit = Math.min(kits.size(), capacity);
            int index = 0;
            for (int r = 0; r < CONTENT_ROWS && index < limit; r++) {
                int count = Math.min(PER_ROW, limit - index);
                int[] slots = centeredSlots(1 + r, count);
                for (int i = 0; i < count; i++) {
                    place(slots[i], kits.get(index++));
                }
            }
        }
        int[] footer = centeredSlots(rows() - 1, 2);
        backToMenu(footer[0]);
        closeButton(footer[1]);
    }

    /** Vrai si tous les slots configures tiennent dans les lignes de contenu (colonnes 1..7). */
    private boolean fitsContentArea(List<KitDef> kits) {
        Set<Integer> seen = new HashSet<>();
        for (KitDef kit : kits) {
            int slot = kit.slot();
            if (slot < 0) {
                return false;
            }
            int row = slot / 9;
            int col = slot % 9;
            if (row < 1 || row > CONTENT_ROWS || col < 1 || col > 7 || !seen.add(slot)) {
                return false;
            }
        }
        return true;
    }

    private void place(int slot, KitDef kit) {
        boolean unlocked = service.unlocked(player, kit);
        long cooldown = service.cooldownLeft(player, kit);
        List<String> lore = new ArrayList<>(Text.color(kit.description()));
        if (!unlocked) {
            lore.add("&cKit verrouillé");
        } else if (cooldown > 0) {
            lore.add("&eDisponible dans &f" + Text.duration(cooldown));
        } else {
            lore.add("&aDisponible");
        }
        Material icon = unlocked ? kit.icon() : Material.BARRIER;
        set(slot, Items.of(icon, (unlocked ? "&a&l" : "&7&l") + Text.plain(kit.name()), lore), event -> {
            Fx.click(player);
            new KitPreviewGui(plugin, service, player, kit).open();
        });
    }
}
