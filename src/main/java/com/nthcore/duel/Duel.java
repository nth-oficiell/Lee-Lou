package com.nthcore.duel;

import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/**
 * Un duel en cours ou en compte a rebours. Les deux joueurs partagent la meme
 * instance afin que l'etat reste coherent quel que soit le participant.
 */
final class Duel {

    private final UUID first;
    private final UUID second;
    private final String firstName;
    private final String secondName;
    private final Snapshot firstSaved;
    private final Snapshot secondSaved;
    private final long wager;
    private boolean active;
    private BukkitTask countdown;

    Duel(UUID first, String firstName, Snapshot firstSaved,
         UUID second, String secondName, Snapshot secondSaved, long wager) {
        this.first = first;
        this.firstName = firstName;
        this.firstSaved = firstSaved;
        this.second = second;
        this.secondName = secondName;
        this.secondSaved = secondSaved;
        this.wager = Math.max(0L, wager);
    }

    long wager() {
        return wager;
    }

    UUID first() {
        return first;
    }

    UUID second() {
        return second;
    }

    String firstName() {
        return firstName;
    }

    String secondName() {
        return secondName;
    }

    boolean has(UUID player) {
        return first.equals(player) || second.equals(player);
    }

    UUID other(UUID player) {
        return first.equals(player) ? second : first;
    }

    String name(UUID player) {
        return first.equals(player) ? firstName : secondName;
    }

    String opponentName(UUID player) {
        return first.equals(player) ? secondName : firstName;
    }

    Snapshot saved(UUID player) {
        return first.equals(player) ? firstSaved : secondSaved;
    }

    boolean active() {
        return active;
    }

    void active(boolean active) {
        this.active = active;
    }

    void countdown(BukkitTask countdown) {
        this.countdown = countdown;
    }

    void cancelCountdown() {
        if (countdown != null) {
            countdown.cancel();
            countdown = null;
        }
    }
}
