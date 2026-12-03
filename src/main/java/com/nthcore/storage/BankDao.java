package com.nthcore.storage;

import com.nthcore.model.BankEntry;

import java.util.List;
import java.util.UUID;

/** Historique bancaire. */
public final class BankDao {

    private final Database db;

    public BankDao(Database db) {
        this.db = db;
    }

    public void log(UUID uuid, String type, long amount, String detail) {
        db.update("INSERT INTO bank_history (uuid, type, amount, detail, created) VALUES (?, ?, ?, ?, ?)",
                uuid.toString(), type, amount, detail, System.currentTimeMillis());
    }

    public List<BankEntry> history(UUID uuid, int limit) {
        return db.query("SELECT type, amount, detail, created FROM bank_history WHERE uuid = ? ORDER BY created DESC LIMIT ?",
                rs -> new BankEntry(rs.getString("type"), rs.getLong("amount"), rs.getString("detail"),
                        rs.getLong("created")),
                uuid.toString(), limit);
    }
}
