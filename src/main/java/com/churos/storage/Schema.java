package com.churos.storage;

import com.churos.ChurosSMP;

/** Creation du schema de base de donnees (idempotent). */
public final class Schema {

    private final ChurosSMP plugin;
    private final Database db;

    public Schema(ChurosSMP plugin) {
        this.plugin = plugin;
        this.db = plugin.db();
    }

    public void create() {
        String id = db.mysql() ? "BIGINT PRIMARY KEY AUTO_INCREMENT" : "INTEGER PRIMARY KEY AUTOINCREMENT";
        String uid = db.mysql() ? "VARCHAR(36)" : "TEXT";
        String txt = db.mysql() ? "VARCHAR(255)" : "TEXT";

        db.ddl(
                "CREATE TABLE IF NOT EXISTS accounts ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "name " + txt + ","
                        + "balance BIGINT NOT NULL DEFAULT 0,"
                        + "bank BIGINT NOT NULL DEFAULT 0,"
                        + "level INTEGER NOT NULL DEFAULT 1,"
                        + "xp BIGINT NOT NULL DEFAULT 0,"
                        + "kills INTEGER NOT NULL DEFAULT 0,"
                        + "deaths INTEGER NOT NULL DEFAULT 0,"
                        + "blocks BIGINT NOT NULL DEFAULT 0,"
                        + "playtime BIGINT NOT NULL DEFAULT 0,"
                        + "earned BIGINT NOT NULL DEFAULT 0,"
                        + "shards BIGINT NOT NULL DEFAULT 0,"
                        + "tag " + txt + ","
                        + "nick " + txt + ","
                        + "starter_given INTEGER NOT NULL DEFAULT 1)",
                "CREATE TABLE IF NOT EXISTS homes ("
                        + "id " + id + ","
                        + "uuid " + uid + " NOT NULL,"
                        + "name " + txt + " NOT NULL,"
                        + "world " + txt + " NOT NULL,"
                        + "x DOUBLE NOT NULL, y DOUBLE NOT NULL, z DOUBLE NOT NULL,"
                        + "yaw REAL NOT NULL DEFAULT 0, pitch REAL NOT NULL DEFAULT 0,"
                        + "icon " + txt + ","
                        + "UNIQUE (uuid, name))",
                "CREATE TABLE IF NOT EXISTS sanctions ("
                        + "id " + id + ","
                        + "uuid " + uid + " NOT NULL,"
                        + "name " + txt + ","
                        + "type " + txt + " NOT NULL,"
                        + "reason " + txt + ","
                        + "staff " + txt + ","
                        + "created BIGINT NOT NULL,"
                        + "expires BIGINT,"
                        + "active INTEGER NOT NULL DEFAULT 1,"
                        + "ip " + txt + ")",
                "CREATE TABLE IF NOT EXISTS ips ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "ip " + txt + " NOT NULL,"
                        + "updated BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS ip_history ("
                        + "uuid " + uid + " NOT NULL,"
                        + "ip " + txt + " NOT NULL,"
                        + "updated BIGINT NOT NULL,"
                        + "PRIMARY KEY (uuid, ip))",
                "CREATE TABLE IF NOT EXISTS auth ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "name " + txt + ","
                        + "hash " + (db.mysql() ? "VARCHAR(120)" : "TEXT") + " NOT NULL,"
                        + "registered BIGINT NOT NULL,"
                        + "last_login BIGINT NOT NULL DEFAULT 0,"
                        + "failed INTEGER NOT NULL DEFAULT 0,"
                        + "locked_until BIGINT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS sessions ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "expires BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS orders ("
                        + "id " + id + ","
                        + "owner " + uid + " NOT NULL,"
                        + "owner_name " + txt + ","
                        + "material " + txt + " NOT NULL,"
                        + "amount INTEGER NOT NULL,"
                        + "remaining INTEGER NOT NULL,"
                        + "unit_price BIGINT NOT NULL,"
                        + "created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS deliveries ("
                        + "uuid " + uid + " NOT NULL,"
                        + "material " + txt + " NOT NULL,"
                        + "amount INTEGER NOT NULL,"
                        + "PRIMARY KEY (uuid, material))",
                "CREATE TABLE IF NOT EXISTS order_history ("
                        + "id " + id + ","
                        + "order_id BIGINT NOT NULL,"
                        + "buyer " + uid + ","
                        + "buyer_name " + txt + ","
                        + "amount INTEGER NOT NULL,"
                        + "total BIGINT NOT NULL,"
                        + "created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS ah ("
                        + "id " + id + ","
                        + "seller " + uid + " NOT NULL,"
                        + "seller_name " + txt + ","
                        + "item " + (db.mysql() ? "LONGTEXT" : "TEXT") + " NOT NULL,"
                        + "price BIGINT NOT NULL,"
                        + "created BIGINT NOT NULL,"
                        + "expires BIGINT NOT NULL,"
                        + "sold INTEGER NOT NULL DEFAULT 0,"
                        + "buyer " + uid + ")",
                "CREATE TABLE IF NOT EXISTS ah_history ("
                        + "id " + id + ","
                        + "listing_id BIGINT NOT NULL,"
                        + "seller " + uid + ","
                        + "buyer " + uid + ","
                        + "price BIGINT NOT NULL,"
                        + "created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS bank_history ("
                        + "id " + id + ","
                        + "uuid " + uid + " NOT NULL,"
                        + "type " + txt + " NOT NULL,"
                        + "amount BIGINT NOT NULL,"
                        + "detail " + txt + ","
                        + "created BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS daily ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "last_claim BIGINT NOT NULL DEFAULT 0,"
                        + "streak INTEGER NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS calendar ("
                        + "uuid " + uid + " NOT NULL,"
                        + "day INTEGER NOT NULL,"
                        + "claimed BIGINT NOT NULL,"
                        + "PRIMARY KEY (uuid, day))",
                "CREATE TABLE IF NOT EXISTS quest_progress ("
                        + "uuid " + uid + " NOT NULL,"
                        + "quest " + txt + " NOT NULL,"
                        + "period " + txt + " NOT NULL,"
                        + "progress INTEGER NOT NULL DEFAULT 0,"
                        + "claimed INTEGER NOT NULL DEFAULT 0,"
                        + "PRIMARY KEY (uuid, quest, period))",
                "CREATE TABLE IF NOT EXISTS settings ("
                        + "uuid " + uid + " NOT NULL,"
                        + "skey " + txt + " NOT NULL,"
                        + "svalue " + txt + ","
                        + "PRIMARY KEY (uuid, skey))",
                "CREATE TABLE IF NOT EXISTS reports ("
                        + "id " + id + ","
                        + "reporter " + uid + " NOT NULL,"
                        + "reporter_name " + txt + ","
                        + "target " + uid + " NOT NULL,"
                        + "target_name " + txt + ","
                        + "reason " + txt + " NOT NULL,"
                        + "created BIGINT NOT NULL,"
                        + "status " + txt + " NOT NULL DEFAULT 'OPEN',"
                        + "handled_by " + txt + ","
                        + "handled_at BIGINT)",
                "CREATE TABLE IF NOT EXISTS ignores ("
                        + "uuid " + uid + " NOT NULL,"
                        + "target " + uid + " NOT NULL,"
                        + "PRIMARY KEY (uuid, target))",
                "CREATE TABLE IF NOT EXISTS prefixes ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "prefix " + txt + " NOT NULL,"
                        + "updated BIGINT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS bw_stats ("
                        + "uuid " + uid + " PRIMARY KEY,"
                        + "name " + txt + ","
                        + "wins INTEGER NOT NULL DEFAULT 0,"
                        + "losses INTEGER NOT NULL DEFAULT 0,"
                        + "kills INTEGER NOT NULL DEFAULT 0,"
                        + "deaths INTEGER NOT NULL DEFAULT 0,"
                        + "beds INTEGER NOT NULL DEFAULT 0,"
                        + "games INTEGER NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS player_roles ("
                        + "uuid " + uid + " NOT NULL,"
                        + "role " + txt + " NOT NULL,"
                        + "expires BIGINT NOT NULL DEFAULT 0,"
                        + "PRIMARY KEY (uuid, role))"
        );

        // Migration douce : ajoute la colonne shards aux anciennes bases.
        boolean hasShards;
        if (db.mysql()) {
            hasShards = db.queryOne("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'accounts' AND COLUMN_NAME = 'shards'",
                    rs -> rs.getString(1)) != null;
        } else {
            java.util.List<String> columns = db.query("PRAGMA table_info(accounts)", rs -> rs.getString("name"));
            hasShards = columns.contains("shards");
        }
        if (!hasShards) {
            try {
                db.ddl("ALTER TABLE accounts ADD COLUMN shards BIGINT NOT NULL DEFAULT 0");
            } catch (StorageException ignored) {
                // Colonne deja presente.
            }
        }
        // Migration douce : argent de depart deja verse (1 pour les anciens comptes).
        if (!hasColumn("accounts", "starter_given")) {
            try {
                db.ddl("ALTER TABLE accounts ADD COLUMN starter_given INTEGER NOT NULL DEFAULT 1");
            } catch (StorageException ignored) {
                // Colonne deja presente.
            }
        }
        // Migration douce : expiration des roles temporaires.
        if (!hasColumn("player_roles", "expires")) {
            try {
                db.ddl("ALTER TABLE player_roles ADD COLUMN expires BIGINT NOT NULL DEFAULT 0");
            } catch (StorageException ignored) {
                // Colonne deja presente.
            }
        }

        // Migration douce : historique des IP (limite de comptes par IP).
        try {
            db.ddl(db.mysql()
                    ? "INSERT IGNORE INTO ip_history (uuid, ip, updated) SELECT uuid, ip, updated FROM ips"
                    : "INSERT OR IGNORE INTO ip_history (uuid, ip, updated) SELECT uuid, ip, updated FROM ips");
        } catch (StorageException ignored) {
            // Historique deja initialise.
        }

        index("idx_orders_material", "CREATE INDEX {IF} idx_orders_material ON orders (material)");
        index("idx_orders_owner", "CREATE INDEX {IF} idx_orders_owner ON orders (owner)");
        index("idx_ah_sold", "CREATE INDEX {IF} idx_ah_sold ON ah (sold, expires)");
        index("idx_ah_seller", "CREATE INDEX {IF} idx_ah_seller ON ah (seller)");
        index("idx_sanctions_uuid", "CREATE INDEX {IF} idx_sanctions_uuid ON sanctions (uuid, active)");
        index("idx_bank_uuid", "CREATE INDEX {IF} idx_bank_uuid ON bank_history (uuid)");
        index("idx_accounts_balance", "CREATE INDEX {IF} idx_accounts_balance ON accounts (balance)");
        index("idx_calendar_uuid", "CREATE INDEX {IF} idx_calendar_uuid ON calendar (uuid)");
        index("idx_reports_status", "CREATE INDEX {IF} idx_reports_status ON reports (status, created)");
        index("idx_ignores_uuid", "CREATE INDEX {IF} idx_ignores_uuid ON ignores (uuid)");
        index("idx_bw_stats_wins", "CREATE INDEX {IF} idx_bw_stats_wins ON bw_stats (wins, kills)");
        index("idx_ip_history_ip", "CREATE INDEX {IF} idx_ip_history_ip ON ip_history (ip)");
    }

    private boolean hasColumn(String table, String column) {
        if (db.mysql()) {
            return db.queryOne("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS "
                    + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                    rs -> rs.getString(1), table, column) != null;
        }
        return db.query("PRAGMA table_info(" + table + ")", rs -> rs.getString("name")).contains(column);
    }

    private void index(String name, String sql) {
        String statement = sql.replace("{IF}", db.mysql() ? "" : "IF NOT EXISTS ");
        try {
            db.ddl(statement);
        } catch (StorageException e) {
            // Index deja present : sans consequence.
            plugin.getLogger().fine("Index " + name + " deja existant.");
        }
    }
}
