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
        int updated = db.update("UPDATE ips SET ip = ?, updated = ? WHERE uuid = ?", ip, System.currentTimeMillis(),
                uuid.toString());
        if (updated == 0) {
            db.update("INSERT INTO ips (uuid, ip, updated) VALUES (?, ?, ?)", uuid.toString(), ip,
                    System.currentTimeMillis());
        }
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
        return db.query("SELECT ip FROM ips WHERE uuid = ?", rs -> rs.getString(1), uuid.toString());
    }

    public record LinkedAccount(UUID uuid, String name, long updated) {
    }

    /** Comptes ayant partage au moins une IP avec ce joueur. */
    public List<LinkedAccount> linkedAccounts(UUID uuid) {
        return db.query("SELECT i2.uuid, a.name, i2.updated FROM ips i1 "
                        + "JOIN ips i2 ON i1.ip = i2.ip "
                        + "LEFT JOIN accounts a ON a.uuid = i2.uuid "
                        + "WHERE i1.uuid = ? AND i2.uuid <> ? ORDER BY i2.updated DESC",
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
