package com.nthcore.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** Tableau de bord administrateur : joueurs, economie, ventes et BedWars. */
public final class ServerStatsGui extends Gui {

    public record Snapshot(int online, int max, long accounts, long balance, long bank, long shards,
                           long ahSales, long ahVolume, long openOrders, long bwGames, long bwWins,
                           long bwPlayers, long activeSanctions, double tps, int entities, int chunks) {
        public long totalMoney() {
            return balance + bank;
        }
    }

    private final Snapshot snapshot;

    public ServerStatsGui(NTHCore plugin, Player player, Snapshot snapshot) {
        super(plugin, player);
        this.snapshot = snapshot;
    }

    @Override
    public String title() {
        return "&8» &c&lStats du serveur";
    }

    @Override
    public int rows() {
        return 4;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.of(Material.NETHER_STAR, "&c&lTableau de bord",
                List.of("&7TPS : &a" + String.format(Locale.ROOT, "%.2f", snapshot.tps()))));

        int[] top = centeredSlots(1, 3);
        set(top[0], Items.of(Material.PLAYER_HEAD, "&b&lJoueurs", List.of(
                "&7En ligne : &f" + snapshot.online() + "&7/&f" + snapshot.max(),
                "&7Comptes : &f" + Text.number(snapshot.accounts()))));
        set(top[1], Items.of(Material.GOLD_INGOT, "&6&lEconomie", List.of(
                "&7Total : &e" + Text.money(snapshot.totalMoney()),
                "&7Especes : &f" + Text.money(snapshot.balance())
                        + " &8• &7Banque : &f" + Text.money(snapshot.bank()),
                "&7Shards : &b" + Text.number(snapshot.shards()))));
        set(top[2], Items.of(Material.GOLD_BLOCK, "&e&lHotel des ventes", List.of(
                "&7Ventes : &f" + Text.number(snapshot.ahSales())
                        + " &8• &7Volume : &e" + Text.money(snapshot.ahVolume()),
                "&7Commandes ouvertes : &f" + Text.number(snapshot.openOrders()))));

        int[] bottom = centeredSlots(2, 3);
        set(bottom[0], Items.of(Material.IRON_SWORD, "&a&lBedWars", List.of(
                "&7Parties : &f" + Text.number(snapshot.bwGames())
                        + " &8• &7Victoires : &f" + Text.number(snapshot.bwWins()),
                "&7Joueurs classes : &f" + Text.number(snapshot.bwPlayers()))));
        set(bottom[1], Items.of(Material.BARRIER, "&c&lSanctions",
                List.of("&7Actives : &f" + Text.number(snapshot.activeSanctions()))));
        set(bottom[2], Items.of(Material.CLOCK, "&7&lPerformances", List.of(
                "&7TPS : &a" + String.format(Locale.ROOT, "%.2f", snapshot.tps()),
                "&7Entites : &f" + Text.number(snapshot.entities())
                        + " &8• &7Chunks : &f" + Text.number(snapshot.chunks()))));
        closeButton(31);
    }
}
