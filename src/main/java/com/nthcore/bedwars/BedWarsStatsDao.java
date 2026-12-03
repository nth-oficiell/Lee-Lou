package com.nthcore.bedwars;

import com.nthcore.storage.Database;

import java.util.List;
import java.util.UUID;

/** Statistiques BedWars persistantes, une ligne par joueur. */
public final class BedWarsStatsDao {

    public record Stats(UUID uuid, String name, int wins, int losses, int kills,
                        int deaths, int beds, int games) {
        public int played() {
            return games;
        }

        public double winRate() {
            return games == 0 ? 0D : (wins * 100D) / games;
        }
    }

    private final Database db;

    public BedWarsStatsDao(Database db) {
        this.db = db;
    }

    public Stats get(UUID uuid) {
        return db.queryOne("SELECT uuid, name, wins, losses, kills, deaths, beds, games "
                        + "FROM bw_stats WHERE uuid = ?",
                rs -> new Stats(UUID.fromString(rs.getString(1)), rs.getString(2),
                        rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6),
                        rs.getInt(7), rs.getInt(8)),
                uuid.toString());
    }

    public Stats byName(String name) {
        return db.queryOne("SELECT uuid, name, wins, losses, kills, deaths, beds, games "
                        + "FROM bw_stats WHERE LOWER(name) = LOWER(?)",
                rs -> new Stats(UUID.fromString(rs.getString(1)), rs.getString(2),
                        rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6),
                        rs.getInt(7), rs.getInt(8)),
                name);
    }

    /** Ajoute une partie terminee aux statistiques du joueur. */
    public void record(UUID uuid, String name, boolean win, int kills, int deaths, int beds) {
        Stats current = get(uuid);
        if (current == null) {
            db.update("INSERT INTO bw_stats (uuid, name, wins, losses, kills, deaths, beds, games) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, 1)",
                    uuid.toString(), name, win ? 1 : 0, win ? 0 : 1,
                    Math.max(0, kills), Math.max(0, deaths), Math.max(0, beds));
            return;
        }
        db.update("UPDATE bw_stats SET name = ?, wins = ?, losses = ?, kills = ?, deaths = ?, "
                        + "beds = ?, games = ? WHERE uuid = ?",
                name,
                current.wins() + (win ? 1 : 0),
                current.losses() + (win ? 0 : 1),
                current.kills() + Math.max(0, kills),
                current.deaths() + Math.max(0, deaths),
                current.beds() + Math.max(0, beds),
                current.games() + 1,
                uuid.toString());
    }

    public List<Stats> top(int limit) {
        int safe = Math.max(1, Math.min(25, limit));
        return db.query("SELECT uuid, name, wins, losses, kills, deaths, beds, games "
                        + "FROM bw_stats ORDER BY wins DESC, kills DESC, games ASC LIMIT ?",
                rs -> new Stats(UUID.fromString(rs.getString(1)), rs.getString(2),
                        rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6),
                        rs.getInt(7), rs.getInt(8)),
                safe);
    }
}
