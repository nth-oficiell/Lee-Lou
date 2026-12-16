package com.nthcore.anticheat;

import org.bukkit.Location;
import org.bukkit.Material;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mesures en memoire pour un joueur : violations, clics, portee, historique de
 * position (compensation de latence), recul, blocs et derniere position au sol.
 * Tout est manipule sur le thread principal.
 */
final class PlayerData {

    private final EnumMap<CheckType, Integer> violations = new EnumMap<>(CheckType.class);
    private final EnumMap<CheckType, Long> lastAlerts = new EnumMap<>(CheckType.class);
    private final EnumMap<CheckType, Long> lastFlags = new EnumMap<>(CheckType.class);
    private final EnumMap<CheckType, String> lastInfos = new EnumMap<>(CheckType.class);

    private final Deque<Long> clicks = new ArrayDeque<>();
    private final Deque<Flag> flags = new ArrayDeque<>();
    private final Deque<Long> clickIntervals = new ArrayDeque<>();
    private final Deque<Hit> hits = new ArrayDeque<>();
    private final Deque<Long> breakTimes = new ArrayDeque<>();
    private final Deque<Long> placeTimes = new ArrayDeque<>();
    private final Deque<Long> moveTimes = new ArrayDeque<>();
    private final Deque<Trail> trail = new ArrayDeque<>();

    private Location lastGround;
    private Location lastLocation;
    private long graceUntil;
    private int ascendingTicks;
    private int speedTicks;
    private int hoverTicks;
    private int airTicks;
    private int gravityTicks;
    private int reachBuffer;
    private int lookBuffer;
    private double lastDy;
    private long knockbackUntil;
    private long windChargeUntil;
    private long velocityUntil;
    private double velocityExpected;
    private double velocityMoved;
    private int velocityTicks;
    private long lastClickAt;
    private long lastAttackAt;
    private double reachSum;
    private int reachCount;
    private int totems;
    private int placed;
    private int broken;
    private int kills;
    private int deaths;
    private boolean fallArmed;
    private long breakStartedAt;
    private Material breakMaterial;
    private Location breakBlock;
    private boolean alerts = true;
    private boolean punished;

    int increment(CheckType type) {
        int value = violations.getOrDefault(type, 0) + 1;
        violations.put(type, value);
        return value;
    }

    int count(CheckType type) {
        return violations.getOrDefault(type, 0);
    }

    int totalViolations() {
        int total = 0;
        for (int value : violations.values()) {
            total += value;
        }
        return total;
    }

    long lastAlert(CheckType type) {
        return lastAlerts.getOrDefault(type, 0L);
    }

    void alertAt(CheckType type, long time) {
        lastAlerts.put(type, time);
    }

    long lastFlagAt(CheckType type) {
        return lastFlags.getOrDefault(type, 0L);
    }

    void lastFlagAt(CheckType type, long time) {
        lastFlags.put(type, time);
    }

    void logFlag(CheckType type, String info) {
        flags.addLast(new Flag(System.currentTimeMillis(), type, info == null ? "" : info));
        while (flags.size() > 40) {
            flags.removeFirst();
        }
    }

    List<Flag> recentFlags(int limit) {
        List<Flag> out = new ArrayList<>();
        int max = Math.max(1, limit);
        var iterator = flags.descendingIterator();
        while (iterator.hasNext() && out.size() < max) {
            out.add(iterator.next());
        }
        return out;
    }

    void reset() {
        violations.clear();
        lastAlerts.clear();
        lastFlags.clear();
        lastInfos.clear();
        flags.clear();
        clicks.clear();
        clickIntervals.clear();
        hits.clear();
        breakTimes.clear();
        placeTimes.clear();
        moveTimes.clear();
        trail.clear();
        ascendingTicks = 0;
        speedTicks = 0;
        hoverTicks = 0;
        airTicks = 0;
        gravityTicks = 0;
        reachBuffer = 0;
        lookBuffer = 0;
        lastDy = 0D;
        knockbackUntil = 0L;
        windChargeUntil = 0L;
        clearVelocity();
        lastClickAt = 0L;
        lastAttackAt = 0L;
        reachSum = 0D;
        reachCount = 0;
        totems = 0;
        placed = 0;
        broken = 0;
        kills = 0;
        deaths = 0;
        fallArmed = false;
        punished = false;
    }

    boolean punished() {
        return punished;
    }

    void punished(boolean punished) {
        this.punished = punished;
    }

    String lastInfo(CheckType type) {
        return lastInfos.getOrDefault(type, "");
    }

    void lastInfo(CheckType type, String info) {
        lastInfos.put(type, info == null ? "" : info);
    }

    void decay() {
        for (Map.Entry<CheckType, Integer> entry : violations.entrySet()) {
            if (entry.getValue() > 0) {
                entry.setValue(entry.getValue() - 1);
            }
        }
    }

    Location lastGround() {
        return lastGround;
    }

    void lastGround(Location location) {
        this.lastGround = location == null ? null : location.clone();
    }

    Location lastLocation() {
        return lastLocation;
    }

    void lastLocation(Location location) {
        this.lastLocation = location == null ? null : location.clone();
    }

    long graceUntil() {
        return graceUntil;
    }

    void graceUntil(long time) {
        this.graceUntil = time;
    }

    int ascendingTicks() {
        return ascendingTicks;
    }

    void ascendingTicks(int value) {
        this.ascendingTicks = Math.max(0, value);
    }

    int speedTicks() {
        return speedTicks;
    }

    void speedTicks(int value) {
        this.speedTicks = Math.max(0, value);
    }

    int hoverTicks() {
        return hoverTicks;
    }

    void hoverTicks(int value) {
        this.hoverTicks = Math.max(0, value);
    }

    int airTicks() {
        return airTicks;
    }

    void airTicks(int value) {
        this.airTicks = Math.max(0, value);
    }

    int gravityTicks() {
        return gravityTicks;
    }

    void gravityTicks(int value) {
        this.gravityTicks = Math.max(0, value);
    }

    int reachBuffer() {
        return reachBuffer;
    }

    void reachBuffer(int value) {
        this.reachBuffer = Math.max(0, value);
    }

    int lookBuffer() {
        return lookBuffer;
    }

    void lookBuffer(int value) {
        this.lookBuffer = Math.max(0, value);
    }

    double lastDy() {
        return lastDy;
    }

    void lastDy(double value) {
        this.lastDy = value;
    }

    long knockbackUntil() {
        return knockbackUntil;
    }

    void knockbackUntil(long time) {
        this.knockbackUntil = time;
    }

    long windChargeUntil() {
        return windChargeUntil;
    }

    void windChargeUntil(long time) {
        this.windChargeUntil = time;
    }

    long velocityUntil() {
        return velocityUntil;
    }

    double velocityExpected() {
        return velocityExpected;
    }

    double velocityMoved() {
        return velocityMoved;
    }

    int velocityTicks() {
        return velocityTicks;
    }

    void armVelocity(long until, double expected) {
        this.velocityUntil = until;
        this.velocityExpected = expected;
        this.velocityMoved = 0D;
        this.velocityTicks = 0;
    }

    void addVelocityMove(double horizontal) {
        this.velocityMoved += Math.max(0D, horizontal);
        this.velocityTicks++;
    }

    void clearVelocity() {
        velocityUntil = 0L;
        velocityExpected = 0D;
        velocityMoved = 0D;
        velocityTicks = 0;
    }

    void recordTrail(Location location, long now) {
        if (location == null) {
            return;
        }
        trail.addLast(new Trail(location.clone(), now));
        while (!trail.isEmpty() && now - trail.peekFirst().time() > 1000L) {
            trail.removeFirst();
        }
        while (trail.size() > 45) {
            trail.removeFirst();
        }
    }

    /** Position du joueur a l'instant demande (le plus proche avant ce temps). */
    Location trailAt(long time) {
        if (trail.isEmpty()) {
            return null;
        }
        Trail before = null;
        for (Trail point : trail) {
            if (point.time() <= time) {
                before = point;
            } else {
                break;
            }
        }
        Location location = before == null ? trail.peekFirst().location() : before.location();
        return location == null ? null : location.clone();
    }

    void clearTrail() {
        trail.clear();
    }

    void recordMove(long now) {
        moveTimes.addLast(now);
        while (!moveTimes.isEmpty() && now - moveTimes.peekFirst() > 5000L) {
            moveTimes.removeFirst();
        }
    }

    int movesInFiveSeconds(long now) {
        while (!moveTimes.isEmpty() && now - moveTimes.peekFirst() > 5000L) {
            moveTimes.removeFirst();
        }
        return moveTimes.size();
    }

    void clearMoves() {
        moveTimes.clear();
    }

    void click(long now) {
        clicks.addLast(now);
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) {
            clicks.removeFirst();
        }
        if (lastClickAt > 0L) {
            clickIntervals.addLast(now - lastClickAt);
            while (clickIntervals.size() > 40) {
                clickIntervals.removeFirst();
            }
        }
        lastClickAt = now;
    }

    int cps() {
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) {
            clicks.removeFirst();
        }
        return clicks.size();
    }

    int clickSamples() {
        return clickIntervals.size();
    }

    /** Ecart-type des intervalles en millisecondes ; bas = clics machines. */
    double intervalDeviation() {
        if (clickIntervals.size() < 2) {
            return Double.MAX_VALUE;
        }
        double mean = 0D;
        for (long value : clickIntervals) {
            mean += value;
        }
        mean /= clickIntervals.size();
        double variance = 0D;
        for (long value : clickIntervals) {
            double delta = value - mean;
            variance += delta * delta;
        }
        return Math.sqrt(variance / clickIntervals.size());
    }

    void attack(long now) {
        this.lastAttackAt = now;
    }

    long lastAttackAt() {
        return lastAttackAt;
    }

    void hit(UUID target, long now) {
        hits.addLast(new Hit(target, now));
        while (!hits.isEmpty() && now - hits.peekFirst().time() > 400L) {
            hits.removeFirst();
        }
    }

    int distinctTargets() {
        Set<UUID> targets = new HashSet<>();
        for (Hit hit : hits) {
            targets.add(hit.target());
        }
        return targets.size();
    }

    void addReach(double distance) {
        reachSum += Math.max(0D, distance);
        reachCount++;
    }

    double averageReach() {
        return reachCount == 0 ? 0D : reachSum / reachCount;
    }

    int reachSamples() {
        return reachCount;
    }

    void totem() {
        totems++;
    }

    int totems() {
        return totems;
    }

    void placed() {
        placed++;
    }

    int placedCount() {
        return placed;
    }

    void broken() {
        broken++;
    }

    int brokenCount() {
        return broken;
    }

    void kill() {
        kills++;
    }

    int kills() {
        return kills;
    }

    void death() {
        deaths++;
    }

    int deaths() {
        return deaths;
    }

    void recordBreak(long now) {
        breakTimes.addLast(now);
        while (!breakTimes.isEmpty() && now - breakTimes.peekFirst() > 1000L) {
            breakTimes.removeFirst();
        }
    }

    int breaksInSecond() {
        long now = System.currentTimeMillis();
        while (!breakTimes.isEmpty() && now - breakTimes.peekFirst() > 1000L) {
            breakTimes.removeFirst();
        }
        return breakTimes.size();
    }

    void recordPlace(long now) {
        placeTimes.addLast(now);
        while (!placeTimes.isEmpty() && now - placeTimes.peekFirst() > 1000L) {
            placeTimes.removeFirst();
        }
    }

    int placesInSecond() {
        long now = System.currentTimeMillis();
        while (!placeTimes.isEmpty() && now - placeTimes.peekFirst() > 1000L) {
            placeTimes.removeFirst();
        }
        return placeTimes.size();
    }

    void startBreak(Material material, Location location, long now) {
        this.breakMaterial = material;
        this.breakBlock = location == null ? null : location.clone();
        this.breakStartedAt = now;
    }

    long breakStartedAt() {
        return breakStartedAt;
    }

    Material breakMaterial() {
        return breakMaterial;
    }

    Location breakBlock() {
        return breakBlock;
    }

    void clearBreak() {
        breakStartedAt = 0L;
        breakMaterial = null;
        breakBlock = null;
    }

    boolean fallArmed() {
        return fallArmed;
    }

    void fallArmed(boolean value) {
        this.fallArmed = value;
    }

    boolean alerts() {
        return alerts;
    }

    void toggleAlerts() {
        alerts = !alerts;
    }

    private record Hit(UUID target, long time) {
    }

    private record Trail(Location location, long time) {
    }

    public record Flag(long time, CheckType type, String info) {
    }
}
