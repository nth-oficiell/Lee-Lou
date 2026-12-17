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
        return 5;
    }

    @Override
    public void render() {
        frame();
        set(4, Items.glowButton(Material.NETHER_STAR, "&c&lTableau de bord",
                List.of("&7Etat du serveur en direct.",
                        "&7TPS : &a" + String.format(Locale.ROOT, "%.2f", snapshot.tps()))));
        set(11, Items.of(Material.PLAYER_HEAD, "&b&lJoueurs",
                List.of("&7En ligne : &f" + snapshot.online() + "&7/&f" + snapshot.max(),
                        "&7Comptes : &f" + Text.number(snapshot.accounts()))));
        set(12, Items.of(Material.GOLD_INGOT, "&6&lEconomie",
                List.of("&7Argent total : &e" + Text.money(snapshot.totalMoney()),
                        "&7Especes : &f" + Text.money(snapshot.balance()),
                        "&7Banque : &f" + Text.money(snapshot.bank()),
                        "&7Shards : &b" + Text.number(snapshot.shards()))));
        set(13, Items.of(Material.GOLD_BLOCK, "&e&lHotel des ventes",
                List.of("&7Ventes AH : &f" + Text.number(snapshot.ahSales()),
                        "&7Volume : &e" + Text.money(snapshot.ahVolume()),
                        "&7Commandes ouvertes : &f" + Text.number(snapshot.openOrders()))));
        set(14, Items.of(Material.IRON_SWORD, "&a&lBedWars",
                List.of("&7Parties jouees : &f" + Text.number(snapshot.bwGames()),
                        "&7Victoires totales : &f" + Text.number(snapshot.bwWins()),
                        "&7Joueurs classes : &f" + Text.number(snapshot.bwPlayers()))));
        set(15, Items.of(Material.BARRIER, "&c&lSanctions",
                List.of("&7Sanctions actives : &f" + Text.number(snapshot.activeSanctions()))));
        set(16, Items.of(Material.CLOCK, "&7&lPerformances",
                List.of("&7TPS : &a" + String.format(Locale.ROOT, "%.2f", snapshot.tps()),
                        "&7Entités : &f" + Text.number(snapshot.entities()),
                        "&7Chunks chargés : &f" + Text.number(snapshot.chunks()))));
        closeButton(40);
    }
}
