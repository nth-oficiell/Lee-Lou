package com.churos.command;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

/** /stats-serveur : tableau de bord admin (joueurs, argent, ventes, BedWars). */
public final class ServerStatsCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public ServerStatsCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        ServerStatsGui.Snapshot snapshot;
        try {
            long[] accounts = plugin.db().queryOne(
                    "SELECT COUNT(*), COALESCE(SUM(balance), 0), COALESCE(SUM(bank), 0), COALESCE(SUM(shards), 0) "
                            + "FROM accounts",
                    rs -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4)});
            long[] ah = plugin.db().queryOne(
                    "SELECT COUNT(*), COALESCE(SUM(price), 0) FROM ah_history",
                    rs -> new long[]{rs.getLong(1), rs.getLong(2)});
            long openOrders = plugin.db().count("SELECT COUNT(*) FROM orders WHERE remaining > 0");
            long[] bw = plugin.db().queryOne(
                    "SELECT COALESCE(SUM(games), 0), COALESCE(SUM(wins), 0), COUNT(*) FROM bw_stats",
                    rs -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3)});
            long activeSanctions = plugin.db().count("SELECT COUNT(*) FROM sanctions WHERE active = 1");
            double tps = Bukkit.getTPS().length > 0 ? Bukkit.getTPS()[0] : 20D;
            int entities = 0;
            int chunks = 0;
            for (org.bukkit.World world : Bukkit.getWorlds()) {
                entities += world.getEntities().size();
                chunks += world.getLoadedChunks().length;
            }
            snapshot = new ServerStatsGui.Snapshot(
                    Bukkit.getOnlinePlayers().size(), Bukkit.getMaxPlayers(),
                    accounts == null ? 0 : accounts[0],
                    accounts == null ? 0 : accounts[1],
                    accounts == null ? 0 : accounts[2],
                    accounts == null ? 0 : accounts[3],
                    ah == null ? 0 : ah[0],
                    ah == null ? 0 : ah[1],
                    openOrders,
                    bw == null ? 0 : bw[0],
                    bw == null ? 0 : bw[1],
                    bw == null ? 0 : bw[2],
                    activeSanctions,
                    tps,
                    entities,
                    chunks);
        } catch (RuntimeException e) {
            plugin.msg().send(sender, "general.database-error");
            return true;
        }
        if (sender instanceof Player player) {
            new ServerStatsGui(plugin, player, snapshot).open();
            return true;
        }
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&c&lStats du serveur");
        plugin.msg().sendRaw(sender, "&7Joueurs : &f" + snapshot.online() + "&7/&f" + snapshot.max()
                + " &8| &7Comptes : &f" + Text.number(snapshot.accounts()));
        plugin.msg().sendRaw(sender, "&7Argent total : &e" + Text.money(snapshot.totalMoney())
                + " &8(&7especes &f" + Text.money(snapshot.balance())
                + "&8, &7banque &f" + Text.money(snapshot.bank()) + "&8)");
        plugin.msg().sendRaw(sender, "&7Shards : &b" + Text.number(snapshot.shards())
                + " &8| &7Ventes AH : &f" + Text.number(snapshot.ahSales())
                + " &8(&e" + Text.money(snapshot.ahVolume()) + "&8)"
                + " &8| &7Commandes ouvertes : &f" + Text.number(snapshot.openOrders()));
        plugin.msg().sendRaw(sender, "&7BedWars : &f" + Text.number(snapshot.bwGames()) + " parties, &a"
                + Text.number(snapshot.bwWins()) + " victoires, &f" + Text.number(snapshot.bwPlayers())
                + " joueurs classes");
        plugin.msg().sendRaw(sender, "&7Sanctions actives : &f" + Text.number(snapshot.activeSanctions())
                + " &8| &7TPS : &a" + String.format(Locale.ROOT, "%.2f", snapshot.tps()));
        plugin.msg().sendRaw(sender, "&7Entités : &f" + Text.number(snapshot.entities())
                + " &8| &7Chunks chargés : &f" + Text.number(snapshot.chunks()));
        return true;
    }
}
