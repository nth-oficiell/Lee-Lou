package com.nthcore.bedwars;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Niveaux d'améliorations et pièges actifs d'une équipe. */
public final class TeamUpgrades {

    private final EnumMap<TeamUpgrade, Integer> levels = new EnumMap<>(TeamUpgrade.class);
    private final EnumSet<TrapType> traps = EnumSet.noneOf(TrapType.class);

    public int level(TeamUpgrade upgrade) {
        return levels.getOrDefault(upgrade, 0);
    }

    public boolean upgrade(TeamUpgrade upgrade) {
        int current = level(upgrade);
        if (current >= upgrade.maxLevel()) {
            return false;
        }
        levels.put(upgrade, current + 1);
        return true;
    }

    public boolean maxed(TeamUpgrade upgrade) {
        return level(upgrade) >= upgrade.maxLevel();
    }

    public boolean addTrap(TrapType trap) {
        return traps.add(trap);
    }

    public boolean hasTrap(TrapType trap) {
        return traps.contains(trap);
    }

    public boolean removeTrap(TrapType trap) {
        return traps.remove(trap);
    }

    public Set<TrapType> traps() {
        return Collections.unmodifiableSet(traps);
    }

    public boolean hasTraps() {
        return !traps.isEmpty();
    }

    public Map<TeamUpgrade, Integer> levels() {
        return Collections.unmodifiableMap(levels);
    }

    public void clear() {
        levels.clear();
        traps.clear();
    }
}
