package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Vote pour l'arene BedWars avec apercu des maps en GUI. */
public final class BedWarsVoteGui extends Gui {

    private static final int[] SLOTS = {11, 13, 15};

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
        return 4;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.NETHER_STAR, "&e&lChoisis l'arene",
                List.of("&7Le vote est ouvert jusqu'au depart.",
                        "&7L'arene la plus votee et complete est choisie.")), null);
        int total = game.arenaChoiceCount();
        for (int i = 0; i < total && i < SLOTS.length; i++) {
            Arena arena = game.arenaChoice(i);
            boolean complete = arena != null && arena.complete();
            String world = "inconnu";
            if (arena != null && arena.lobby() != null && arena.lobby().getWorld() != null) {
                world = arena.lobby().getWorld().getName();
            }
            List<String> lore = new ArrayList<>();
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add("&7Monde : &f" + world);
            lore.add("&7Etat : " + (complete ? "&aPrete" : "&cIncomplete"));
            lore.add("&7Equipes : &f" + (game.isFourVfour() ? "4v4 (2 equipes)" : "4 equipes"));
            lore.add("&7Votes : &e" + game.voteCount(i));
            lore.add("&8▬▬▬▬▬▬▬▬▬▬▬▬");
            lore.add(complete ? "&eClic pour voter" : "&cArene indisponible");
            int choice = i + 1;
            set(SLOTS[i], Items.of(Material.FILLED_MAP, "&e&lArene " + choice, lore),
                    event -> {
                        Fx.click(player);
                        game.vote(player, choice);
                        refresh();
                    });
        }
        closeButton(31);
    }
}
