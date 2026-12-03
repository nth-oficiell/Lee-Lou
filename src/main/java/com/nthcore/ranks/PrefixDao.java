package com.nthcore.ranks;

import com.nthcore.storage.Database;

import java.util.UUID;

/** Acces a la table prefixes, sans cache : le cache est tenu par {@link Prefixes}. */
final class PrefixDao {

    private final Database db;

    PrefixDao(Database db) {
        this.db = db;
    }

    String get(UUID uuid) {
        return db.queryOne("SELECT prefix FROM prefixes WHERE uuid = ?",
                rs -> rs.getString(1), uuid.toString());
    }

    void set(UUID uuid, String prefix) {
        long now = System.currentTimeMillis();
        int updated = db.update("UPDATE prefixes SET prefix = ?, updated = ? WHERE uuid = ?",
                prefix, now, uuid.toString());
        if (updated == 0) {
            db.update("INSERT INTO prefixes (uuid, prefix, updated) VALUES (?, ?, ?)",
                    uuid.toString(), prefix, now);
        }
    }

    void clear(UUID uuid) {
        db.update("DELETE FROM prefixes WHERE uuid = ?", uuid.toString());
    }
}
