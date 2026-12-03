package com.nthcore.storage;

import java.util.UUID;

/** Acces SQL aux comptes d'authentification et aux sessions. */
public final class AuthDao {

    private final Database db;

    public AuthDao(Database db) {
        this.db = db;
    }

    public record AuthRecord(UUID uuid, String name, String hash, long registered, long lastLogin,
                             int failed, long lockedUntil) {
    }

    private AuthRecord map(java.sql.ResultSet rs) throws java.sql.SQLException {
        try {
            return new AuthRecord(UUID.fromString(rs.getString("uuid")), rs.getString("name"), rs.getString("hash"),
                    rs.getLong("registered"), rs.getLong("last_login"), rs.getInt("failed"),
                    rs.getLong("locked_until"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public AuthRecord get(UUID uuid) {
        return db.queryOne("SELECT * FROM auth WHERE uuid = ?", this::map, uuid.toString());
    }

    public AuthRecord getByName(String name) {
        return db.queryOne("SELECT * FROM auth WHERE LOWER(name) = LOWER(?)", this::map, name);
    }

    public boolean exists(UUID uuid) {
        return db.count("SELECT COUNT(*) FROM auth WHERE uuid = ?", uuid.toString()) > 0;
    }

    public void create(UUID uuid, String name, String hash) {
        db.update("INSERT INTO auth (uuid, name, hash, registered, last_login, failed, locked_until) "
                        + "VALUES (?, ?, ?, ?, 0, 0, 0)",
                uuid.toString(), name, hash, System.currentTimeMillis());
    }

    public void updateName(UUID uuid, String name) {
        db.update("UPDATE auth SET name = ? WHERE uuid = ?", name, uuid.toString());
    }

    public void updatePassword(UUID uuid, String hash) {
        db.update("UPDATE auth SET hash = ? WHERE uuid = ?", hash, uuid.toString());
    }

    public void recordLogin(UUID uuid) {
        db.update("UPDATE auth SET last_login = ?, failed = 0, locked_until = 0 WHERE uuid = ?",
                System.currentTimeMillis(), uuid.toString());
    }

    public void setFailed(UUID uuid, int failed) {
        db.update("UPDATE auth SET failed = ? WHERE uuid = ?", failed, uuid.toString());
    }

    public void setLockedUntil(UUID uuid, long until) {
        db.update("UPDATE auth SET locked_until = ? WHERE uuid = ?", until, uuid.toString());
    }

    public void setSession(UUID uuid, long expires) {
        int updated = db.update("UPDATE sessions SET expires = ? WHERE uuid = ?", expires, uuid.toString());
        if (updated == 0) {
            db.update("INSERT INTO sessions (uuid, expires) VALUES (?, ?)", uuid.toString(), expires);
        }
    }

    public Long session(UUID uuid) {
        return db.queryOne("SELECT expires FROM sessions WHERE uuid = ?", rs -> rs.getLong(1), uuid.toString());
    }

    public void clearSession(UUID uuid) {
        db.update("DELETE FROM sessions WHERE uuid = ?", uuid.toString());
    }

    public int clearExpiredSessions() {
        return db.update("DELETE FROM sessions WHERE expires <= ?", System.currentTimeMillis());
    }

    public int countAccounts() {
        return (int) db.count("SELECT COUNT(*) FROM auth");
    }
}
