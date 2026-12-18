package com.nthcore.storage;

import com.nthcore.model.Sanction;
import com.nthcore.model.Sanction.SanctionType;

import java.util.List;
import java.util.UUID;

/** Acces SQL aux sanctions et aux adresses IP. */
public final class SanctionsDao {

    private final Database db;

    public SanctionsDao(Database db) {
        this.db = db;
    }

    private Sanction map(java.sql.ResultSet rs) throws java.sql.SQLException {
        long expires = rs.getLong("expires");
        Long expiresAt = rs.wasNull() ? null : expires;
        UUID uuid;
        try {
            uuid = UUID.fromString(rs.getString("uuid"));
        } catch (IllegalArgumentException e) {
            uuid = new UUID(0L, 0L);
        }
        return new Sanction(
                rs.getLong("id"),
                uuid,
                rs.getString("name"),
                SanctionType.valueOf(rs.getString("type")),
                rs.getString("reason"),
                rs.getString("staff"),
                rs.getLong("created"),
                expiresAt,
                rs.getInt("active") == 1,
                rs.getString("ip"));
    }

    public long create(UUID target, String targetName, SanctionType type, String reason, String staff,
                       Long expiresAt, String ip) {
        return db.insert("INSERT INTO sanctions (uuid, name, type, reason, staff, created, expires, active, ip) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, 1, ?)",
                target.toString(), targetName, type.name(), reason, staff, System.currentTimeMillis(), expiresAt, ip);
    }

    public List<Sanction> history(UUID target) {
        return db.query("SELECT * FROM sanctions WHERE uuid = ? ORDER BY created DESC", this::map, target.toString());
    }

    public List<Sanction> allByType(SanctionType type) {
        return db.query("SELECT * FROM sanctions WHERE type = ? ORDER BY created DESC", this::map, type.name());
    }

    public boolean delete(long id) {
        return db.update("DELETE FROM sanctions WHERE id = ?", id) > 0;
    }

    public List<Sanction> history(UUID target, SanctionType type) {
        return db.query("SELECT * FROM sanctions WHERE uuid = ? AND type = ? ORDER BY created DESC",
                this::map, target.toString(), type.name());
    }

    public List<Sanction> active(UUID target) {
        return db.query("SELECT * FROM sanctions WHERE uuid = ? AND active = 1 AND (expires IS NULL OR expires > ?) "
                        + "ORDER BY created DESC",
                this::map, target.toString(), System.currentTimeMillis());
    }

    public Sanction active(UUID target, SanctionType type) {
        return db.queryOne("SELECT * FROM sanctions WHERE uuid = ? AND type = ? AND active = 1 "
                        + "AND (expires IS NULL OR expires > ?) ORDER BY created DESC",
                this::map, target.toString(), type.name(), System.currentTimeMillis());
    }

    public List<Sanction> activeByIp(String ip) {
        return db.query("SELECT * FROM sanctions WHERE type = 'IPBAN' AND ip = ? AND active = 1 "
                        + "AND (expires IS NULL OR expires > ?) ORDER BY created DESC",
                this::map, ip, System.currentTimeMillis());
    }

    public Sanction activeByIpValue(String ip) {
        List<Sanction> list = activeByIp(ip);
        return list.isEmpty() ? null : list.get(0);
    }

    public boolean deactivate(long id) {
        return db.update("UPDATE sanctions SET active = 0 WHERE id = ?", id) > 0;
    }

    public int deactivate(UUID target, SanctionType type) {
        return db.update("UPDATE sanctions SET active = 0 WHERE uuid = ? AND type = ? AND active = 1",
                target.toString(), type.name());
    }

    public int deactivateIp(String ip) {
        return db.update("UPDATE sanctions SET active = 0 WHERE type = 'IPBAN' AND ip = ? AND active = 1", ip);
    }

    public int expireOutdated() {
        return db.update("UPDATE sanctions SET active = 0 WHERE active = 1 AND expires IS NOT NULL AND expires <= ?",
                System.currentTimeMillis());
    }

    public void saveIp(UUID uuid, String ip) {
        long now = System.currentTimeMillis();
        db.inTransaction(connection -> {
            try (java.sql.PreparedStatement ps = connection.prepareStatement(
                    "UPDATE ips SET ip = ?, updated = ? WHERE uuid = ?")) {
                ps.setString(1, ip);
                ps.setLong(2, now);
                ps.setString(3, uuid.toString());
                if (ps.executeUpdate() == 0) {
                    try (java.sql.PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO ips (uuid, ip, updated) VALUES (?, ?, ?)")) {
                        insert.setString(1, uuid.toString());
                        insert.setString(2, ip);
                        insert.setLong(3, now);
                        insert.executeUpdate();
                    }
                }
            }
            try (java.sql.PreparedStatement ps = connection.prepareStatement(
                    "UPDATE ip_history SET updated = ? WHERE uuid = ? AND ip = ?")) {
                ps.setLong(1, now);
                ps.setString(2, uuid.toString());
                ps.setString(3, ip);
                if (ps.executeUpdate() == 0) {
                    try (java.sql.PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO ip_history (uuid, ip, updated) VALUES (?, ?, ?)")) {
                        insert.setString(1, uuid.toString());
                        insert.setString(2, ip);
                        insert.setLong(3, now);
                        insert.executeUpdate();
                    }
                }
            }
            return null;
        });
    }

    /** UUID des comptes deja lies a cette IP (hors UUID exclu). */
    public List<UUID> uuidsOnIp(String ip, UUID exclude) {
        if (ip == null) {
            return List.of();
        }
        List<UUID> rows = exclude == null
                ? db.query("SELECT DISTINCT uuid FROM ip_history WHERE ip = ?", rs -> parseUuid(rs.getString(1)), ip)
                : db.query("SELECT DISTINCT uuid FROM ip_history WHERE ip = ? AND uuid <> ?",
                        rs -> parseUuid(rs.getString(1)), ip, exclude.toString());
        List<UUID> out = new java.util.ArrayList<>();
        for (UUID id : rows) {
            if (id != null) {
                out.add(id);
            }
        }
        return out;
    }

    private static UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    /** Vrai si ce compte a deja ete vu avec cette IP. */
    public boolean hasIp(UUID uuid, String ip) {
        if (uuid == null || ip == null) {
            return false;
        }
        return db.count("SELECT COUNT(*) FROM ip_history WHERE uuid = ? AND ip = ?", uuid.toString(), ip) > 0;
    }

    public String ipOf(UUID uuid) {
        return db.queryOne("SELECT ip FROM ips WHERE uuid = ?", rs -> rs.getString(1), uuid.toString());
    }

    public UUID uuidOfIp(String ip) {
        return db.queryOne("SELECT uuid FROM ips WHERE ip = ? ORDER BY updated DESC", rs -> {
            try {
                return UUID.fromString(rs.getString(1));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }, ip);
    }

    public List<String> knownIps(UUID uuid) {
        List<String> history = db.query("SELECT ip FROM ip_history WHERE uuid = ? ORDER BY updated DESC",
                rs -> rs.getString(1), uuid.toString());
        if (!history.isEmpty()) {
            return history;
        }
        return db.query("SELECT ip FROM ips WHERE uuid = ?", rs -> rs.getString(1), uuid.toString());
    }

    public record LinkedAccount(UUID uuid, String name, long updated) {
    }

    /** Comptes ayant partage au moins une IP avec ce joueur. */
    public List<LinkedAccount> linkedAccounts(UUID uuid) {
        return db.query("SELECT i2.uuid, a.name, MAX(i2.updated) AS updated FROM ip_history i1 "
                        + "JOIN ip_history i2 ON i1.ip = i2.ip "
                        + "LEFT JOIN accounts a ON a.uuid = i2.uuid "
                        + "WHERE i1.uuid = ? AND i2.uuid <> ? "
                        + "GROUP BY i2.uuid, a.name ORDER BY updated DESC",
                rs -> {
                    UUID id;
                    try {
                        id = UUID.fromString(rs.getString(1));
                    } catch (IllegalArgumentException e) {
                        return null;
                    }
                    return new LinkedAccount(id, rs.getString(2), rs.getLong(3));
                }, uuid.toString(), uuid.toString());
    }
}
