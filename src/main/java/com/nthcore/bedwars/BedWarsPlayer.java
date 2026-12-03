package com.nthcore.bedwars;

import org.bukkit.scoreboard.Scoreboard;

import java.util.UUID;

/** Etat d'un joueur dans le lobby ou la partie. */
public final class BedWarsPlayer {

    private final UUID uuid;
    private final String name;
    private final Snapshot snapshot;
    private final Scoreboard previousScoreboard;
    private TeamColor team;
    private boolean alive = true;
    private boolean eliminated;
    private int kills;
    private int deaths;
    private int beds;

    public BedWarsPlayer(UUID uuid, String name, Snapshot snapshot, Scoreboard previousScoreboard) {
        this.uuid = uuid;
        this.name = name;
        this.snapshot = snapshot;
        this.previousScoreboard = previousScoreboard;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    public Scoreboard previousScoreboard() {
        return previousScoreboard;
    }

    public TeamColor team() {
        return team;
    }

    public void team(TeamColor team) {
        this.team = team;
    }

    public boolean alive() {
        return alive && !eliminated;
    }

    public void alive(boolean alive) {
        this.alive = alive;
    }

    public boolean eliminated() {
        return eliminated;
    }

    public void eliminate() {
        this.alive = false;
        this.eliminated = true;
    }

    public int kills() {
        return kills;
    }

    public void addKill() {
        this.kills++;
    }

    public int deaths() {
        return deaths;
    }

    public void addDeath() {
        this.deaths++;
    }

    public int beds() {
        return beds;
    }

    public void addBed() {
        this.beds++;
    }
}
