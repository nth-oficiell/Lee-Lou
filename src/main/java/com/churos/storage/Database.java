package com.churos.storage;

import com.churos.ChurosSMP;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Couche JDBC unique du plugin. Une seule connexion est partagee et protegee
 * par un verrou : SQLite n'accepte qu'un ecrivain, et cela evite toute course
 * entre le thread principal et les workers asynchrones.
 *
 * Toutes les requetes sont preparees (aucune concatenation de valeurs) et les
 * erreurs SQL sont journalisees puis remontees en StorageException.
 */
public final class Database {

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    private final ChurosSMP plugin;
    private final Object lock = new Object();
    private Connection connection;
    private boolean mysql;

    public Database(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public void connect() throws SQLException {
        String type = plugin.cfg().main().str("database.type", "SQLITE").toUpperCase(java.util.Locale.ROOT);
        this.mysql = type.equals("MYSQL") || type.equals("MARIADB");
        synchronized (lock) {
            if (mysql) {
                try {
                    Class.forName("org.mariadb.jdbc.Driver");
                } catch (ClassNotFoundException e) {
                    throw new SQLException("Driver MariaDB introuvable", e);
                }
                String host = plugin.cfg().main().str("database.mysql.host", "127.0.0.1");
                int port = plugin.cfg().main().integer("database.mysql.port", 3306);
                String name = plugin.cfg().main().str("database.mysql.database", "churos");
                String user = plugin.cfg().main().str("database.mysql.user", "churos");
                String password = plugin.cfg().main().str("database.mysql.password", "");
                boolean ssl = plugin.cfg().main().bool("database.mysql.ssl", false);
                String url = "jdbc:mariadb://" + host + ":" + port + "/" + name
                        + "?useSsl=" + ssl + "&allowPublicKeyRetrieval=true&autoReconnect=true";
                this.connection = DriverManager.getConnection(url, user, password);
            } else {
                try {
                    Class.forName("org.sqlite.JDBC");
                } catch (ClassNotFoundException e) {
                    throw new SQLException("Driver SQLite introuvable", e);
                }
                File file = new File(plugin.getDataFolder(), plugin.cfg().main().str("database.file", "churos.db"));
                File parent = file.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new SQLException("Impossible de creer le dossier " + parent);
                }
                this.connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
                try (Statement st = connection.createStatement()) {
                    st.execute("PRAGMA journal_mode=WAL");
                    st.execute("PRAGMA synchronous=NORMAL");
                    st.execute("PRAGMA busy_timeout=5000");
                    st.execute("PRAGMA foreign_keys=ON");
                }
            }
            connection.setAutoCommit(true);
            plugin.getLogger().info("Base de donnees connectee (" + (mysql ? "MySQL/MariaDB" : "SQLite") + ").");
        }
    }

    public boolean mysql() {
        return mysql;
    }

    public boolean connected() {
        synchronized (lock) {
            try {
                return connection != null && !connection.isClosed();
            } catch (SQLException e) {
                return false;
            }
        }
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        synchronized (lock) {
            try (PreparedStatement ps = prepare(sql, params); ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    T value = mapper.map(rs);
                    if (value != null) {
                        out.add(value);
                    }
                }
                return out;
            } catch (SQLException e) {
                throw fail(sql, e);
            }
        }
    }

    public <T> T queryOne(String sql, RowMapper<T> mapper, Object... params) {
        List<T> list = query(sql, mapper, params);
        return list.isEmpty() ? null : list.get(0);
    }

    public long count(String sql, Object... params) {
        Long value = queryOne(sql, rs -> rs.getLong(1), params);
        return value == null ? 0L : value;
    }

    public int update(String sql, Object... params) {
        synchronized (lock) {
            try (PreparedStatement ps = prepare(sql, params)) {
                return ps.executeUpdate();
            } catch (SQLException e) {
                throw fail(sql, e);
            }
        }
    }

    public long insert(String sql, Object... params) {
        synchronized (lock) {
            try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bind(ps, params);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? keys.getLong(1) : 0L;
                }
            } catch (SQLException e) {
                throw fail(sql, e);
            }
        }
    }

    public <T> T inTransaction(SqlWork<T> work) {
        synchronized (lock) {
            try {
                connection.setAutoCommit(false);
                try {
                    T result = work.run(connection);
                    connection.commit();
                    return result;
                } catch (SQLException e) {
                    connection.rollback();
                    throw e;
                } finally {
                    connection.setAutoCommit(true);
                }
            } catch (SQLException e) {
                throw fail("transaction", e);
            }
        }
    }

    /** Execute un script DDL (une instruction par entree). */
    public void ddl(String... statements) {
        synchronized (lock) {
            try (Statement st = connection.createStatement()) {
                for (String sql : statements) {
                    st.executeUpdate(sql);
                }
            } catch (SQLException e) {
                throw fail("DDL", e);
            }
        }
    }

    private PreparedStatement prepare(String sql, Object... params) throws SQLException {
        PreparedStatement ps = connection.prepareStatement(sql);
        bind(ps, params);
        return ps;
    }

    private void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            if (value instanceof Enum<?> e) {
                value = e.name();
            }
            ps.setObject(i + 1, value);
        }
    }

    private StorageException fail(String sql, SQLException e) {
        plugin.getLogger().log(Level.SEVERE, "Erreur SQL : " + sql, e);
        return new StorageException("Erreur SQL", e);
    }

    public void close() {
        synchronized (lock) {
            if (connection == null) {
                return;
            }
            try {
                connection.close();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "Fermeture de la base impossible", e);
            } finally {
                connection = null;
            }
        }
    }
}
