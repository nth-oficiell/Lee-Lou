package com.churos.ranks;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import com.churos.model.Account;
import com.churos.staff.StaffModule;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Scoreboard lateral ChurosSMP. Un tableau par joueur est cree ; si un autre
 * module (BedWars) possede deja un objectif "bw", on ne touche a rien.
 */
public final class Sidebar implements Listener {

    private static final String OBJECTIVE = "churos";
    private static final String DEFAULT_TITLE = "&8» &b&lCHUROS SMP &8«";
    private static final int MAX_LINES = 15;
    private static final String SEPARATOR = "&8▬▬▬▬▬▬▬▬▬▬";

    private final ChurosSMP plugin;
    private final Prefixes prefixes;
    private final Map<UUID, List<Team>> teams = new HashMap<>();

    public Sidebar(ChurosSMP plugin, Prefixes prefixes) {
        this.plugin = plugin;
        this.prefixes = prefixes;
    }

    public void refreshAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
    }

    public boolean enabled(Player player) {
        return plugin.prefs().enabled(player.getUniqueId(), "scoreboard", true);
    }

    /** Bascule le scoreboard ; retourne le nouvel etat. */
    public boolean toggle(Player player) {
        boolean value = plugin.prefs().toggle(player.getUniqueId(), "scoreboard", true);
        if (value) {
            refresh(player);
        } else {
            clear(player);
        }
        return value;
    }

    public void refresh(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!plugin.cfg().main().bool("scoreboard.enabled", true) || !enabled(player)) {
            clear(player);
            return;
        }
        Scoreboard current = player.getScoreboard();
        // BedWars gere sa propre sidebar : ne pas l'ecraser.
        if (current != null && current.getObjective("bw") != null) {
            return;
        }
        Scoreboard board = current != null && current.getObjective(OBJECTIVE) != null
                ? current
                : Bukkit.getScoreboardManager().getNewScoreboard();
        if (board != current) {
            player.setScoreboard(board);
        }
        Objective objective = board.getObjective(OBJECTIVE);
        if (objective == null) {
            objective = board.registerNewObjective(OBJECTIVE, "dummy");
        }
        objective.setDisplayName(Text.color(plugin.cfg().main().str("scoreboard.title", DEFAULT_TITLE)));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

        List<String> lines = lines(player);
        List<Team> existing = teams.computeIfAbsent(player.getUniqueId(), key -> new ArrayList<>());
        int count = Math.min(lines.size(), MAX_LINES);
        for (int index = 0; index < count; index++) {
            String entry = "§" + Integer.toHexString(index) + "§r";
            Team team = board.getTeam("nth_l" + index);
            if (team == null) {
                team = board.registerNewTeam("nth_l" + index);
            }
            if (!team.hasEntry(entry)) {
                team.addEntry(entry);
            }
            team.setPrefix(Text.color(lines.get(index)));
            objective.getScore(entry).setScore(count - index);
            if (index < existing.size()) {
                existing.set(index, team);
            } else {
                existing.add(team);
            }
        }
        for (int index = count; index < existing.size(); index++) {
            Team team = existing.get(index);
            if (team != null) {
                team.unregister();
            }
        }
        if (existing.size() > count) {
            existing.subList(count, existing.size()).clear();
        }
    }

    public void resetAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            clear(player);
        }
        teams.clear();
    }

    private void clear(Player player) {
        Scoreboard board = player.getScoreboard();
        // Ne jamais effacer la sidebar BedWars quand on coupe celle de ChurosSMP.
        if (board != null && board.getObjective("bw") != null) {
            teams.remove(player.getUniqueId());
            return;
        }
        if (board != null && board.getObjective(OBJECTIVE) != null
                && board != Bukkit.getScoreboardManager().getMainScoreboard()) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
        teams.remove(player.getUniqueId());
    }

    private List<String> lines(Player player) {
        Account account = plugin.accounts().get(player.getUniqueId(), player.getName());
        String prefix = prefixes.colored(player.getUniqueId());
        List<String> lines = new ArrayList<>(10);
        lines.add(SEPARATOR);
        lines.add("&7Joueur &8» &f" + player.getName());
        lines.add("&7Préfixe &8» " + (prefix.isEmpty() ? "&7Aucun" : prefix));
        lines.add("&7Solde &8» &a" + Text.money(plugin.economy().balance(player.getUniqueId())));
        lines.add("&7Banque &8» &6" + Text.money(plugin.economy().bank(player.getUniqueId())));
        lines.add("&7Kills &8» &c" + account.kills + " &8/ &7Morts &8» &f" + account.deaths);
        lines.add("&7Ping &8» &f" + player.getPing() + "ms");
        StaffModule staff = plugin.modules() == null ? null
                : plugin.modules().get("staff", StaffModule.class);
        int online = staff == null ? Bukkit.getOnlinePlayers().size() : staff.visibleOnline(player);
        lines.add("&7En ligne &8» &f" + online);
        lines.add(SEPARATOR);
        lines.add("&bCHUROS SMP");
        return lines;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        teams.remove(event.getPlayer().getUniqueId());
    }
}
