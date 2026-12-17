package com.nthcore.model;

import java.util.UUID;

/** Compte joueur : economie, progression et statistiques. */
public final class Account {

    public final UUID uuid;
    public String name;
    public long balance;
    public long bank;
    public int level = 1;
    public long xp;
    public int kills;
    public int deaths;
    public long blocks;
    public long playtime;
    public long earned;
    public long shards;
    public String tag;
    public String nick;
    /** true si le compte vient d'etre cree (premiere connexion). */
    public boolean fresh;
    /** true si l'argent de depart a deja ete verse (persiste en base). */
    public boolean starterGranted = true;

    private volatile boolean dirty;
    private volatile long version;

    public Account(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public synchronized void markDirty() {
        this.dirty = true;
        this.version++;
    }

    public synchronized boolean consumeDirty() {
        boolean value = dirty;
        dirty = false;
        return value;
    }

    public synchronized boolean isDirty() {
        return dirty;
    }

    public synchronized long version() {
        return version;
    }
}
