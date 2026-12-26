package com.churos.crates;

import com.churos.ChurosSMP;
import com.churos.core.Items;
import com.churos.gui.Gui;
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

    private static final int MAX_CRATES = 21;

    private final CrateService service;

    public CrateGui(ChurosSMP plugin, CrateService service, Player player) {
        super(plugin, player);
        this.service = service;
    }

    @Override
    public String title() {
        return "&8» &b&lCaisses CHUROS";
    }

    @Override
    public int rows() {
        // 4 lignes jusqu'a 14 caisses (7 par ligne), 5 lignes au-dela.
        return service.crates().size() <= 14 ? 4 : 5;
    }

    @Override
    public void render() {
        border();
        set(4, Items.glowButton(Material.BEACON, "&b&l✦ CAISSES CHUROS ✦",
                List.of("&7Clés en ta possession : &f" + totalKeys(),
                        "&7Obtiens des clés via les events")));

        List<Crate> crates = new ArrayList<>(service.crates());
        int total = Math.min(crates.size(), MAX_CRATES);
        int index = 0;
        for (int rowOffset = 0; index < total; rowOffset++) {
            int count = Math.min(7, total - index);
            int[] slots = centeredSlots(1 + rowOffset, count);
            for (int i = 0; i < count; i++) {
                Crate crate = crates.get(index++);
                int keys = service.keys(player, crate);
                List<String> lore = new ArrayList<>();
                lore.add("&7Récompenses : &f" + crate.rewards().size());
                lore.add("&7Tes clés : &e" + keys);
                if (keys <= 0) {
                    lore.add("&cIl te faut une clé");
                }
                set(slots[i], Items.glowButton(crate.icon(), crate.name(), lore),
                        event -> {
                            com.churos.core.Fx.click(player);
                            service.open(player, crate);
                        });
            }
        }
        closeButton(centeredSlots(rows() - 1, 1)[0]);
    }

    private int totalKeys() {
        int total = 0;
        for (Crate crate : service.crates()) {
            total += service.keys(player, crate);
        }
        return total;
    }

    private void border() {
        int last = rows() - 1;
        for (int slot = 0; slot < 9; slot++) {
            set(slot, pane(slot));
        }
        for (int row = 1; row < last; row++) {
            set(row * 9, pane(row));
            set(row * 9 + 8, pane(row + 4));
        }
        for (int slot = last * 9; slot < last * 9 + 9; slot++) {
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
