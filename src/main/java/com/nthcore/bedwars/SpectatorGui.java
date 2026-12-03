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

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25};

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
                    List.of("&7La partie est terminée ou personne n'est en vie.")), null);
        }
        for (int i = 0; i < alive.size() && i < SLOTS.length; i++) {
            Player target = alive.get(i);
            TeamColor team = game.teamOf(target);
            set(SLOTS[i], Items.head(target.getUniqueId(), "&f" + target.getName(),
                            List.of("&8▬▬▬▬▬▬▬▬▬▬▬▬",
                                    "&7Équipe : " + (team == null ? "&7-" : team.colored()),
                                    "&7Vie : &c" + Math.round(target.getHealth()),
                                    "",
                                    "&eClic pour le suivre",
                                    "&8▬▬▬▬▬▬▬▬▬▬▬▬")),
                    event -> {
                        Fx.click(player);
                        game.spectate(player, target);
                    });
        }
        closeButton(31);
    }
}
