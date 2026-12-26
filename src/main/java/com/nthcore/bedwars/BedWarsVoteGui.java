package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Vote pour l'arene BedWars avec apercu des maps en GUI. */
public final class BedWarsVoteGui extends Gui {

    private final BedWarsGame game;

    public BedWarsVoteGui(NTHCore plugin, Player player, BedWarsGame game) {
        super(plugin, player);
        this.game = game;
    }

    @Override
    public String title() {
        return "&8» &e&lVote arene";
    }

    @Override
    public int rows() {
        return 3;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.NETHER_STAR, "&e&lChoisis l'arene",
                List.of("&7L'arene la plus votee est choisie.")));
        int total = Math.min(game.arenaChoiceCount(), 7);
        int[] slots = centeredSlots(1, total);
        for (int i = 0; i < total; i++) {
            Arena arena = game.arenaChoice(i);
            boolean complete = arena != null && arena.complete();
            String world = "inconnu";
            if (arena != null && arena.lobby() != null && arena.lobby().getWorld() != null) {
                world = arena.lobby().getWorld().getName();
            }
            List<String> lore = new ArrayList<>();
            lore.add("&7Monde : &f" + world);
            lore.add("&7Etat : " + (complete ? "&aPrete" : "&cIncomplete"));
            lore.add("&7Votes : &e" + game.voteCount(i));
            if (!complete) {
                lore.add("&cArene indisponible");
            }
            int choice = i + 1;
            set(slots[i], Items.of(Material.FILLED_MAP, "&e&lArene " + choice, lore),
                    event -> {
                        Fx.click(player);
                        game.vote(player, choice);
                        refresh();
                    });
        }
        closeButton(centeredSlots(2, 1)[0]);
    }
}
