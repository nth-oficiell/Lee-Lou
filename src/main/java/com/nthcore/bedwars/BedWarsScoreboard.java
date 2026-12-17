package com.nthcore.bedwars;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/** Scoreboard de partie, avec l'objectif "bw" pour ne pas etre ecrase. */
public final class BedWarsScoreboard {

    private static final String OBJECTIVE = "bw";
    private static final String SEPARATOR = ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "----------------";
    private static final String TEAM_LINE = ChatColor.GRAY + "Equipe: ";
    private static final String BED_LINE = ChatColor.GRAY + "Lit: ";
    private static final String KILLS_LINE = ChatColor.GRAY + "Kills: ";
    private static final String TEAMS_LINE = ChatColor.GRAY + "Equipes: ";
    private static final String PLAYERS_LINE = ChatColor.GRAY + "Joueurs: ";
    private static final String WAIT_LINE = ChatColor.GRAY + "En attente...";
    private static final String COUNT_LINE = ChatColor.GRAY + "Depart: ";

    private BedWarsScoreboard() {
    }

    public static void waiting(Player player, int online, int min, int countdown) {
        Scoreboard board = create(player);
        Objective objective = objective(board);
        clearEntries(board);
        set(board, objective, SEPARATOR, 7);
        set(board, objective, WAIT_LINE, 6);
        set(board, objective, ChatColor.GRAY + "Joueurs: " + ChatColor.WHITE + online + "/" + min, 5);
        if (countdown > 0) {
            set(board, objective, COUNT_LINE + ChatColor.YELLOW + countdown + "s", 4);
        } else {
            set(board, objective, ChatColor.GRAY + "En attente de joueurs", 4);
        }
        set(board, objective, SEPARATOR + " ", 3);
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    public static void game(Player player, TeamColor team, boolean bedAlive, int kills,
                            int aliveTeams, int alivePlayers, int totalTeams) {
        Scoreboard board = create(player);
        Objective objective = objective(board);
        clearEntries(board);
        set(board, objective, SEPARATOR, 8);
        set(board, objective, TEAM_LINE + (team == null ? ChatColor.GRAY + "Spectateur" : team.colored()), 7);
        if (team != null) {
            set(board, objective, BED_LINE + (bedAlive
                    ? ChatColor.GREEN + "✔ intact"
                    : ChatColor.RED + "✘ detruit"), 6);
        }
        set(board, objective, KILLS_LINE + ChatColor.YELLOW + kills, 5);
        set(board, objective, TEAMS_LINE + ChatColor.YELLOW + aliveTeams + ChatColor.GRAY + "/" + totalTeams, 4);
        set(board, objective, PLAYERS_LINE + ChatColor.YELLOW + alivePlayers, 3);
        set(board, objective, SEPARATOR + " ", 2);
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
    }

    public static void clear(Player player, Scoreboard previous) {
        if (previous != null) {
            player.setScoreboard(previous);
        } else if (Bukkit.getScoreboardManager() != null) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    private static Scoreboard create(Player player) {
        // Reutilise le tableau existant pour eviter un nouveau scoreboard chaque seconde.
        Scoreboard board = player.getScoreboard();
        if (board != null && board.getObjective(OBJECTIVE) != null) {
            return board;
        }
        if (Bukkit.getScoreboardManager() == null) {
            return board;
        }
        Scoreboard fresh = Bukkit.getScoreboardManager().getNewScoreboard();
        player.setScoreboard(fresh);
        return fresh;
    }

    /** Efface les anciennes lignes avant de reecrire la sidebar sur le meme scoreboard. */
    private static void clearEntries(Scoreboard board) {
        for (String entry : new java.util.ArrayList<>(board.getEntries())) {
            board.resetScores(entry);
        }
    }

    private static Objective objective(Scoreboard board) {
        Objective objective = board.getObjective(OBJECTIVE);
        if (objective == null) {
            objective = board.registerNewObjective(OBJECTIVE, "dummy", "§e§lBED WARS");
        }
        return objective;
    }

    private static void set(Scoreboard board, Objective objective, String entry, int score) {
        // Les entrees doivent rester uniques et courtes.
        String value = entry.length() > 40 ? entry.substring(0, 40) : entry;
        board.resetScores(value);
        objective.getScore(value).setScore(score);
    }
}
