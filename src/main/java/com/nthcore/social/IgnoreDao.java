package com.nthcore.social;

import com.nthcore.storage.Database;
import com.nthcore.storage.StorageException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Liste d'ignorés persistante, par joueur. */
public final class IgnoreDao {

    private final Database db;
    private final Map<UUID, Set<UUID>> cache = new ConcurrentHashMap<>();

    public IgnoreDao(Database db) {
        this.db = db;
    }

    /** Cache memoire : le chat asynchrone ne doit pas interroger SQL a chaque message. */
    public boolean ignores(UUID owner, UUID target) {
        return targets(owner).contains(target);
    }

    private Set<UUID> targets(UUID owner) {
        return cache.computeIfAbsent(owner, id -> {
            Set<UUID> set = ConcurrentHashMap.newKeySet();
            set.addAll(db.query("SELECT target FROM ignores WHERE uuid = ?",
                    rs -> UUID.fromString(rs.getString(1)), id.toString()));
            return set;
        });
    }

    public void add(UUID owner, UUID target) {
        if (!targets(owner).add(target)) {
            return;
        }
        try {
            db.update("INSERT INTO ignores (uuid, target) VALUES (?, ?)",
                    owner.toString(), target.toString());
        } catch (StorageException e) {
            // Deja present (double clic) : sans consequence.
        }
    }

    public void remove(UUID owner, UUID target) {
        targets(owner).remove(target);
        db.update("DELETE FROM ignores WHERE uuid = ? AND target = ?",
                owner.toString(), target.toString());
    }

    /** Retourne true si le joueur est desormais ignore. */
    public boolean toggle(UUID owner, UUID target) {
        if (ignores(owner, target)) {
            remove(owner, target);
            return false;
        }
        add(owner, target);
        return true;
    }

    public List<UUID> list(UUID owner) {
        return new ArrayList<>(targets(owner));
    }
}
