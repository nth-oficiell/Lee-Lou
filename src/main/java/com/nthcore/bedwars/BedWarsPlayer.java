package com.nthcore.bedwars;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.scoreboard.Scoreboard;

import java.util.UUID;

/** Etat d'un joueur dans le lobby ou la partie. Aucun inventaire d'avant-partie n'est conserve. */
public final class BedWarsPlayer {

    private final UUID uuid;
    private final String name;
    private final Scoreboard previousScoreboard;
    private final Location previousLocation;
    private final GameMode previousGameMode;
    private final boolean previousAllowFlight;
    private final boolean previousFlying;
    private TeamColor team;
    private boolean alive = true;
    private boolean eliminated;
    private int kills;
    private int deaths;
    private int beds;

    public BedWarsPlayer(UUID uuid, String name, Scoreboard previousScoreboard, Location previousLocation,
                         GameMode previousGameMode, boolean previousAllowFlight, boolean previousFlying) {
        this.uuid = uuid;
        this.name = name;
        this.previousScoreboard = previousScoreboard;
        this.previousLocation = previousLocation == null ? null : previousLocation.clone();
        this.previousGameMode = previousGameMode == null ? GameMode.SURVIVAL : previousGameMode;
        this.previousAllowFlight = previousAllowFlight;
        this.previousFlying = previousFlying;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public Scoreboard previousScoreboard() {
        return previousScoreboard;
    }

    public Location previousLocation() {
        return previousLocation;
    }

    public GameMode previousGameMode() {
        return previousGameMode;
    }

    public boolean previousAllowFlight() {
        return previousAllowFlight;
    }

    public boolean previousFlying() {
        return previousFlying;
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
