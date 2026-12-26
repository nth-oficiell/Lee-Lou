package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** Menu de la boussole spectateur : suivre un joueur encore en vie. */
public final class SpectatorGui extends Gui {

    private final BedWarsGame game;

    public SpectatorGui(NTHCore plugin, Player player, BedWarsGame game) {
        super(plugin, player);
        this.game = game;
    }

    @Override
    public String title() {
        return "&8» &7Boussole spectateur";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        List<Player> alive = game.alivePlayersList();
        if (alive.isEmpty()) {
            set(13, Items.of(Material.BARRIER, "&cAucun joueur en vie",
                    List.of("&7La partie est terminee ou personne n'est en vie.")));
        }
        int shown = Math.min(alive.size(), 14);
        int rowsUsed = (shown + 6) / 7;
        int index = 0;
        for (int r = 0; r < rowsUsed; r++) {
            int count = Math.min(7, shown - index);
            int[] slots = centeredSlots(1 + r, count);
            for (int i = 0; i < count; i++) {
                Player target = alive.get(index++);
                TeamColor team = game.teamOf(target);
                set(slots[i], Items.head(target.getUniqueId(), "&f" + target.getName(),
                                List.of("&7Équipe : " + (team == null ? "&7-" : team.colored()),
                                        "&7Vie : &c" + Math.round(target.getHealth()))),
                        event -> {
                            Fx.click(player);
                            game.spectate(player, target);
                        });
            }
        }
        closeButton(centeredSlots(3, 1)[0]);
    }
}
