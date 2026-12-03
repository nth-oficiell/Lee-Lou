package com.nthcore.social;

import com.nthcore.storage.Database;
import org.bukkit.entity.Player;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

/** Signalements persistants : creation, consultation et traitement. */
public final class ReportDao {

    public record Report(long id, UUID reporter, String reporterName, UUID target, String targetName,
                         String reason, long created, String status, String handledBy, long handledAt) {
    }

    private final Database db;

    public ReportDao(Database db) {
        this.db = db;
    }

    public long create(Player reporter, Player target, String reason) {
        return db.insert(
                "INSERT INTO reports (reporter, reporter_name, target, target_name, reason, created,"
                        + " status, handled_by, handled_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                reporter.getUniqueId().toString(), reporter.getName(),
                target.getUniqueId().toString(), target.getName(),
                reason, System.currentTimeMillis(), "OPEN", null, 0L);
    }

    public List<Report> latestOpen(int limit) {
        return db.query("SELECT * FROM reports WHERE status = ? ORDER BY created DESC LIMIT ?",
                this::map, "OPEN", Math.max(1, limit));
    }

    public Report byId(long id) {
        return db.queryOne("SELECT * FROM reports WHERE id = ?", this::map, id);
    }

    public boolean setStatus(long id, String status, String staff) {
        return db.update("UPDATE reports SET status = ?, handled_by = ?, handled_at = ? WHERE id = ?",
                status, staff == null ? null : staff,
                "HANDLED".equals(status) ? System.currentTimeMillis() : 0L, id) > 0;
    }

    public long openCount() {
        return db.count("SELECT COUNT(*) FROM reports WHERE status = ?", "OPEN");
    }

    private Report map(ResultSet rs) throws SQLException {
        return new Report(
                rs.getLong("id"),
                UUID.fromString(rs.getString("reporter")),
                rs.getString("reporter_name"),
                UUID.fromString(rs.getString("target")),
                rs.getString("target_name"),
                rs.getString("reason"),
                rs.getLong("created"),
                rs.getString("status"),
                rs.getString("handled_by"),
                rs.getLong("handled_at"));
    }
}
