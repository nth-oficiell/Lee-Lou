package com.churos.economy;

import com.churos.ChurosSMP;
import com.churos.model.Account;
import com.churos.storage.AccountsDao;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Cache des comptes. Les ecritures sont regroupees et executees de maniere
 * asynchrone : le thread serveur ne fait jamais d'ecriture SQL pour un solde.
 */
public final class Accounts {

    private final ChurosSMP plugin;
    private final AccountsDao dao;
    private final Map<UUID, Account> cache = new ConcurrentHashMap<>();
    private final Queue<UUID> dirty = new ConcurrentLinkedQueue<>();

    public Accounts(ChurosSMP plugin) {
        this.plugin = plugin;
        this.dao = plugin.accountsDao();
    }

    public Account get(UUID uuid) {
        return get(uuid, null);
    }

    public Account get(UUID uuid, String nameHint) {
        Account cached = cache.get(uuid);
        if (cached != null) {
            return cached;
        }
        synchronized (cache) {
            cached = cache.get(uuid);
            if (cached != null) {
                return cached;
            }
            Account loaded = dao.load(uuid);
            if (loaded == null) {
                loaded = new Account(uuid, nameHint == null ? "" : nameHint);
                loaded.fresh = true;
                loaded.starterGranted = false;
                try {
                    dao.insert(loaded);
                } catch (RuntimeException e) {
                    plugin.getLogger().warning("Creation du compte impossible pour " + uuid + " : " + e.getMessage());
                }
            }
            cache.put(uuid, loaded);
            return loaded;
        }
    }

    public Account getOrCreate(UUID uuid, String name) {
        Account account = get(uuid, name);
        if (name != null && !name.isBlank() && !name.equals(account.name)) {
            account.name = name;
            markDirty(account);
        }
        return account;
    }

    public void markDirty(Account account) {
        account.markDirty();
        dirty.add(account.uuid);
    }

    /** Ecrit un compte immediatement (thread appelant, generalement asynchrone). */
    public void save(Account account) {
        long version = account.version();
        try {
            dao.save(account);
            // Ne retire le drapeau que si aucune modification n'est survenue pendant l'ecriture.
            if (account.version() == version) {
                account.consumeDirty();
            }
        } catch (RuntimeException e) {
            markDirty(account);
            plugin.getLogger().warning("Sauvegarde du compte " + account.uuid + " impossible : " + e.getMessage());
        }
    }

    /** Vide la file des comptes modifies. A appeler depuis un thread asynchrone. */
    public int flushDirty() {
        int count = 0;
        UUID uuid;
        while ((uuid = dirty.poll()) != null) {
            Account account = cache.get(uuid);
            if (account != null && account.isDirty()) {
                save(account);
                count++;
            }
        }
        return count;
    }

    public void flushAll() {
        for (Account account : cache.values()) {
            if (account.isDirty()) {
                save(account);
            }
        }
    }

    public void unload(UUID uuid) {
        Account account = cache.remove(uuid);
        if (account != null) {
            save(account);
            dirty.remove(uuid);
        }
    }

    public Collection<Account> cached() {
        return new ArrayList<>(cache.values());
    }

    public List<Account> top(String column, int limit) {
        return dao.top(column, Math.max(1, Math.min(100, limit)));
    }

    public UUID findByName(String name) {
        UUID uuid = dao.findByName(name);
        if (uuid != null) {
            return uuid;
        }
        for (Account account : cache.values()) {
            if (account.name != null && account.name.equalsIgnoreCase(name)) {
                return account.uuid;
            }
        }
        return null;
    }

    public String nameOf(UUID uuid) {
        Account account = cache.get(uuid);
        if (account != null && account.name != null && !account.name.isBlank()) {
            return account.name;
        }
        return dao.name(uuid);
    }

    public void clear() {
        flushAll();
        cache.clear();
        dirty.clear();
    }
}
