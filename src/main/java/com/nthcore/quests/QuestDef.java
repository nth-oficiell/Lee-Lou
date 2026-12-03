package com.nthcore.quests;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.List;
import java.util.Set;

/** Definition immuable d'une quete chargee depuis quests.yml. */
public record QuestDef(String id, Type type, Period period, int target,
                       Set<Material> materials, Set<EntityType> mobs,
                       long money, long xp, Material icon, String name, List<String> lore) {

    public enum Type {
        MINE_BLOCKS,
        HARVEST,
        KILL_MOBS,
        PVP_KILLS;

        public static Type parse(String raw) {
            if (raw == null) {
                return null;
            }
            try {
                return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    public enum Period {
        DAILY,
        WEEKLY;

        public static Period parse(String raw) {
            if (raw == null) {
                return DAILY;
            }
            try {
                return valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return DAILY;
            }
        }
    }
}
