package com.nthcore.storage;

import com.nthcore.model.Home;

import java.util.List;
import java.util.UUID;

/** Acces SQL aux homes. */
public final class HomesDao {

    private final Database db;

    public HomesDao(Database db) {
        this.db = db;
    }

    private Home map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Home(
                rs.getInt("id"),
                UUID.fromString(rs.getString("uuid")),
                rs.getString("name"),
                rs.getString("world"),
                rs.getDouble("x"), rs.getDouble("y"), rs.getDouble("z"),
                rs.getFloat("yaw"), rs.getFloat("pitch"),
                rs.getString("icon"));
    }

    public List<Home> byOwner(UUID owner) {
        return db.query("SELECT * FROM homes WHERE uuid = ? ORDER BY id ASC", this::map, owner.toString());
    }

    public Home get(UUID owner, String name) {
        return db.queryOne("SELECT * FROM homes WHERE uuid = ? AND LOWER(name) = LOWER(?)", this::map,
                owner.toString(), name);
    }

    public Home byId(int id) {
        return db.queryOne("SELECT * FROM homes WHERE id = ?", this::map, id);
    }

    public int count(UUID owner) {
        return (int) db.count("SELECT COUNT(*) FROM homes WHERE uuid = ?", owner.toString());
    }

    public void save(Home home) {
        Home existing = get(home.owner(), home.name());
        if (existing == null) {
            db.update("INSERT INTO homes (uuid, name, world, x, y, z, yaw, pitch, icon) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    home.owner().toString(), home.name(), home.world(), home.x(), home.y(), home.z(),
                    home.yaw(), home.pitch(), home.icon());
        } else {
            db.update("UPDATE homes SET world = ?, x = ?, y = ?, z = ?, yaw = ?, pitch = ?, icon = ? WHERE id = ?",
                    home.world(), home.x(), home.y(), home.z(), home.yaw(), home.pitch(), home.icon(), existing.id());
        }
    }

    public boolean delete(UUID owner, String name) {
        return db.update("DELETE FROM homes WHERE uuid = ? AND LOWER(name) = LOWER(?)", owner.toString(), name) > 0;
    }

    public boolean deleteById(UUID owner, int id) {
        return db.update("DELETE FROM homes WHERE uuid = ? AND id = ?", owner.toString(), id) > 0;
    }
}
