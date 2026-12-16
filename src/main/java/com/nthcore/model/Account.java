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

    private boolean dirty;

    public Account(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public boolean consumeDirty() {
        boolean value = dirty;
        dirty = false;
        return value;
    }
}
