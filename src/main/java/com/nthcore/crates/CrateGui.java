package com.nthcore.crates;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Liste des caisses disponibles, avec le nombre de cles du joueur. */
public final class CrateGui extends Gui {

    private static final Material[] PATTERN = {
            Material.BLUE_STAINED_GLASS_PANE,
            Material.CYAN_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE,
            Material.BLACK_STAINED_GLASS_PANE
    };

    private static final List<Integer> SLOTS = List.of(
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34);

    private final CrateService service;

    public CrateGui(NTHCore plugin, CrateService service, Player player) {
        super(plugin, player);
        this.service = service;
    }

    @Override
    public String title() {
        return "&8» &b&lCaisses NTH";
    }

    @Override
    public int rows() {
        return 6;
    }

    @Override
    public void render() {
        border();
        set(4, Items.glowButton(Material.BEACON, "&b&l✦ CAISSES NTH ✦",
                List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬",
                        "&7Ouvre une caisse avec une clé.",
                        "&7Les clés s'obtiennent via les events.",
                        "&7Clés en ta possession : &f" + totalKeys(),
                        "&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬")));

        int index = 0;
        for (Crate crate : service.crates()) {
            if (index >= SLOTS.size()) {
                break;
            }
            int keys = service.keys(player, crate);
            List<String> lore = new ArrayList<>();
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add("&7Récompenses : &f" + crate.rewards().size());
            lore.add("&7Tes clés : &e" + keys);
            lore.add("");
            lore.add(keys > 0 ? "&aClic pour ouvrir" : "&cIl te faut une clé");
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬");
            set(SLOTS.get(index), Items.glowButton(crate.icon(), crate.name(), lore),
                    event -> {
                        com.nthcore.core.Fx.click(player);
                        service.open(player, crate);
                    });
            index++;
        }
        for (int slot : SLOTS) {
            if (getInventory().getItem(slot) == null) {
                set(slot, Items.filler(Material.BLACK_STAINED_GLASS_PANE));
            }
        }
        closeButton(49);
    }

    private int totalKeys() {
        int total = 0;
        for (Crate crate : service.crates()) {
            total += service.keys(player, crate);
        }
        return total;
    }

    private void border() {
        for (int slot = 0; slot < 9; slot++) {
            set(slot, pane(slot));
        }
        for (int row = 1; row < 5; row++) {
            set(row * 9, pane(row));
            set(row * 9 + 8, pane(row + 4));
        }
        for (int slot = 45; slot < 54; slot++) {
            set(slot, pane(slot));
        }
    }

    private org.bukkit.inventory.ItemStack pane(int index) {
        return Items.filler(PATTERN[Math.floorMod(index, PATTERN.length)]);
    }

    @Override
    public boolean animated() {
        return true;
    }

    @Override
    public void tick() {
        // Le bandeau reste sobre : aucune reconstruction d'inventaire.
    }
}
