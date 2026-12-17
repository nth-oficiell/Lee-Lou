package com.nthcore.storage;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Acces SQL aux recompenses, quetes et parametres joueurs. */
public final class ProgressDao {

    private final Database db;

    public ProgressDao(Database db) {
        this.db = db;
    }

    public record DailyState(long lastClaim, int streak) {
    }

    public DailyState daily(UUID uuid) {
        DailyState state = db.queryOne("SELECT last_claim, streak FROM daily WHERE uuid = ?",
                rs -> new DailyState(rs.getLong(1), rs.getInt(2)), uuid.toString());
        return state == null ? new DailyState(0L, 0) : state;
    }

    public void saveDaily(UUID uuid, long lastClaim, int streak) {
        int updated = db.update("UPDATE daily SET last_claim = ?, streak = ? WHERE uuid = ?", lastClaim, streak,
                uuid.toString());
        if (updated == 0) {
            db.update("INSERT INTO daily (uuid, last_claim, streak) VALUES (?, ?, ?)", uuid.toString(), lastClaim, streak);
        }
    }

    public Set<Integer> calendarClaims(UUID uuid, int year) {
        int prefix = year * 100;
        Set<Integer> days = new HashSet<>();
        for (int value : db.query("SELECT day FROM calendar WHERE uuid = ? AND day >= ? AND day <= ?",
                rs -> rs.getInt(1), uuid.toString(), prefix, prefix + 99)) {
            days.add(value - prefix);
        }
        // Compatibilite avec les cases deja reclamees avant l'ajout de l'annee.
        if (year == java.time.LocalDate.now().getYear()) {
            for (int value : db.query("SELECT day FROM calendar WHERE uuid = ? AND day BETWEEN 1 AND 24",
                    rs -> rs.getInt(1), uuid.toString())) {
                days.add(value);
            }
        }
        return days;
    }

    public boolean claimCalendar(UUID uuid, int year, int day) {
        return db.update("INSERT INTO calendar (uuid, day, claimed) VALUES (?, ?, ?)",
                uuid.toString(), year * 100 + day, System.currentTimeMillis()) > 0;
    }

    public int questProgress(UUID uuid, String quest, String period) {
        Integer value = db.queryOne("SELECT progress FROM quest_progress WHERE uuid = ? AND quest = ? AND period = ?",
                rs -> rs.getInt(1), uuid.toString(), quest, period);
        return value == null ? 0 : value;
    }

    public int addQuestProgress(UUID uuid, String quest, String period, int amount) {
        int updated = db.update("UPDATE quest_progress SET progress = progress + ? WHERE uuid = ? AND quest = ? AND period = ?",
                amount, uuid.toString(), quest, period);
        if (updated == 0) {
            db.update("INSERT INTO quest_progress (uuid, quest, period, progress, claimed) VALUES (?, ?, ?, ?, 0)",
                    uuid.toString(), quest, period, amount);
            return amount;
        }
        return questProgress(uuid, quest, period);
    }

    public void setQuestProgress(UUID uuid, String quest, String period, int progress) {
        int updated = db.update("UPDATE quest_progress SET progress = ? WHERE uuid = ? AND quest = ? AND period = ?",
                progress, uuid.toString(), quest, period);
        if (updated == 0) {
            db.update("INSERT INTO quest_progress (uuid, quest, period, progress, claimed) VALUES (?, ?, ?, ?, 0)",
                    uuid.toString(), quest, period, progress);
        }
    }

    public boolean questClaimed(UUID uuid, String quest, String period) {
        Integer claimed = db.queryOne("SELECT claimed FROM quest_progress WHERE uuid = ? AND quest = ? AND period = ?",
                rs -> rs.getInt(1), uuid.toString(), quest, period);
        return claimed != null && claimed == 1;
    }

    public void claimQuest(UUID uuid, String quest, String period) {
        db.update("UPDATE quest_progress SET claimed = 1 WHERE uuid = ? AND quest = ? AND period = ?",
                uuid.toString(), quest, period);
    }

    public Map<String, Integer> questProgress(UUID uuid, String period) {
        Map<String, Integer> out = new LinkedHashMap<>();
        List<Map.Entry<String, Integer>> rows = db.query(
                "SELECT quest, progress FROM quest_progress WHERE uuid = ? AND period = ?",
                rs -> Map.entry(rs.getString(1), rs.getInt(2)), uuid.toString(), period);
        for (Map.Entry<String, Integer> entry : rows) {
            out.put(entry.getKey(), entry.getValue());
        }
        return out;
    }

    public Set<String> claimedQuests(UUID uuid, String period) {
        return new HashSet<>(db.query(
                "SELECT quest FROM quest_progress WHERE uuid = ? AND period = ? AND claimed = 1",
                rs -> rs.getString(1), uuid.toString(), period));
    }

    public Map<String, String> settings(UUID uuid) {
        Map<String, String> out = new LinkedHashMap<>();
        List<Map.Entry<String, String>> rows = db.query("SELECT skey, svalue FROM settings WHERE uuid = ?",
                rs -> Map.entry(rs.getString(1), rs.getString(2) == null ? "" : rs.getString(2)), uuid.toString());
        for (Map.Entry<String, String> entry : rows) {
            out.put(entry.getKey(), entry.getValue());
        }
        return out;
    }

    public void setSetting(UUID uuid, String key, String value) {
        int updated = db.update("UPDATE settings SET svalue = ? WHERE uuid = ? AND skey = ?", value, uuid.toString(), key);
        if (updated == 0) {
            db.update("INSERT INTO settings (uuid, skey, svalue) VALUES (?, ?, ?)", uuid.toString(), key, value);
        }
    }
}
