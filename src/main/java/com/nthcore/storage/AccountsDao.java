package com.nthcore.storage;

import com.nthcore.model.Account;

import java.util.List;
import java.util.UUID;

/** Acces SQL aux comptes joueurs. */
public final class AccountsDao {

    private final Database db;

    public AccountsDao(Database db) {
        this.db = db;
    }

    public Account load(UUID uuid) {
        return db.queryOne("SELECT * FROM accounts WHERE uuid = ?", rs -> {
            Account account = new Account(uuid, rs.getString("name"));
            account.balance = rs.getLong("balance");
            account.bank = rs.getLong("bank");
            account.level = rs.getInt("level");
            account.xp = rs.getLong("xp");
            account.kills = rs.getInt("kills");
            account.deaths = rs.getInt("deaths");
            account.blocks = rs.getLong("blocks");
            account.playtime = rs.getLong("playtime");
                                account.earned = rs.getLong("earned");
                    account.shards = rs.getLong("shards");
                    account.tag = rs.getString("tag");
            account.nick = rs.getString("nick");
            account.starterGranted = rs.getInt("starter_given") != 0;
            return account;
        }, uuid.toString());
    }

    public UUID findByName(String name) {
        UUID uuid = db.queryOne("SELECT uuid FROM accounts WHERE LOWER(name) = LOWER(?)", rs -> {
            try {
                return UUID.fromString(rs.getString(1));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }, name);
        return uuid;
    }

    public String name(UUID uuid) {
        return db.queryOne("SELECT name FROM accounts WHERE uuid = ?", rs -> rs.getString(1), uuid.toString());
    }

    public void insert(Account account) {
        db.update("INSERT INTO accounts (uuid, name, balance, bank, level, xp, kills, deaths, blocks, playtime, earned, shards, tag, nick, starter_given) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                account.uuid.toString(), account.name, account.balance, account.bank, account.level, account.xp,
                account.kills, account.deaths, account.blocks, account.playtime, account.earned, account.shards,
                account.tag, account.nick, account.starterGranted ? 1 : 0);
    }

    public void save(Account account) {
        db.update("UPDATE accounts SET name = ?, balance = ?, bank = ?, level = ?, xp = ?, kills = ?, deaths = ?, "
                        + "blocks = ?, playtime = ?, earned = ?, shards = ?, tag = ?, nick = ?, starter_given = ? WHERE uuid = ?",
                account.name, account.balance, account.bank, account.level, account.xp, account.kills,
                account.deaths, account.blocks, account.playtime, account.earned, account.shards, account.tag,
                account.nick, account.starterGranted ? 1 : 0, account.uuid.toString());
    }

    public void updateName(UUID uuid, String name) {
        db.update("UPDATE accounts SET name = ? WHERE uuid = ?", name, uuid.toString());
    }

    public List<Account> top(String column, int limit) {
        String safe = switch (column) {
            case "kills", "deaths", "playtime", "xp", "bank" -> column;
            default -> "balance";
        };
        return db.query("SELECT * FROM accounts ORDER BY " + safe + " DESC LIMIT ?",
                rs -> {
                    UUID uuid;
                    try {
                        uuid = UUID.fromString(rs.getString("uuid"));
                    } catch (IllegalArgumentException e) {
                        return null;
                    }
                    Account account = new Account(uuid, rs.getString("name"));
                    account.balance = rs.getLong("balance");
                    account.bank = rs.getLong("bank");
                    account.level = rs.getInt("level");
                    account.xp = rs.getLong("xp");
                    account.kills = rs.getInt("kills");
                    account.deaths = rs.getInt("deaths");
                    account.blocks = rs.getLong("blocks");
                    account.playtime = rs.getLong("playtime");
                    account.earned = rs.getLong("earned");
                    return account;
                }, limit);
    }
}
