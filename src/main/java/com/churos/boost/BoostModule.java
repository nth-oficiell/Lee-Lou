package com.churos.boost;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Multiplicateurs temporaires /boosty : argent x2, XP x2, shards x2.
 * Un boost peut viser un joueur ou tout le serveur ("all").
 */
public final class BoostModule implements Module {

    public enum Type {
        MONEY("money", "argent"),
        XP("xp", "xp"),
        SHARDS("shards", "shards");

        public final String id;
        public final String label;

        Type(String id, String label) {
            this.id = id;
            this.label = label;
        }

        public static Type parse(String input) {
            if (input == null) {
                return null;
            }
            String clean = input.trim().toLowerCase(java.util.Locale.ROOT);
            return switch (clean) {
                case "money", "argent", "money_double", "$" -> MONEY;
                case "xp", "exp" -> XP;
                case "shards", "shard" -> SHARDS;
                default -> null;
            };
        }
    }

    public record Active(double multiplier, long until) {
        public boolean expired() {
            return until <= System.currentTimeMillis();
        }
    }

    public static final String GLOBAL = "*";

    private final ChurosSMP plugin;
    private final Map<String, EnumMap<Type, Active>> boosts = new HashMap<>();
    private BukkitTask timer;

    public BoostModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "boost";
    }

    @Override
    public void enable() {
        plugin.command("boosty", new BoostCommand(plugin, this));
        timer = Bukkit.getScheduler().runTaskTimer(plugin, this::cleanup, 100L, 100L);
    }

    @Override
    public void disable() {
        if (timer != null) {
            timer.cancel();
        }
        boosts.clear();
    }

    @Override
    public void reload() {
    }

    @Override
    public String status() {
        return activeCount() + " boost(s) actif(s)";
    }

    public void set(String targetKey, Type type, double multiplier, long durationMillis) {
        boosts.computeIfAbsent(targetKey, key -> new EnumMap<>(Type.class))
                .put(type, new Active(multiplier, System.currentTimeMillis() + durationMillis));
    }

    public void clear(String targetKey) {
        if (GLOBAL.equals(targetKey)) {
            boosts.remove(GLOBAL);
            return;
        }
        boosts.remove(targetKey);
    }

    public double multiplier(UUID uuid, Type type) {
        double result = 1D;
        Active global = active(GLOBAL, type);
        if (global != null) {
            result *= global.multiplier();
        }
        if (uuid != null) {
            Active own = active(uuid.toString(), type);
            if (own != null) {
                result *= own.multiplier();
            }
        }
        return result <= 0 ? 1D : result;
    }

    public Active active(String key, Type type) {
        EnumMap<Type, Active> map = boosts.get(key);
        if (map == null) {
            return null;
        }
        Active active = map.get(type);
        if (active == null) {
            return null;
        }
        if (active.expired()) {
            map.remove(type);
            if (map.isEmpty()) {
                boosts.remove(key);
            }
            return null;
        }
        return active;
    }

    public long applyMoney(UUID uuid, long cents) {
        double mult = multiplier(uuid, Type.MONEY);
        return mult == 1D ? cents : Math.round(cents * mult);
    }

    public long applyXp(UUID uuid, long amount) {
        double mult = multiplier(uuid, Type.XP);
        return mult == 1D ? amount : Math.round(amount * mult);
    }

    public long applyShards(UUID uuid, long amount) {
        double mult = multiplier(uuid, Type.SHARDS);
        return mult == 1D ? amount : Math.round(amount * mult);
    }

    public Map<String, EnumMap<Type, Active>> all() {
        cleanup();
        return boosts;
    }

    public int activeCount() {
        cleanup();
        int count = 0;
        for (EnumMap<Type, Active> map : boosts.values()) {
            count += map.size();
        }
        return count;
    }

    private void cleanup() {
        for (String key : new java.util.ArrayList<>(boosts.keySet())) {
            EnumMap<Type, Active> map = boosts.get(key);
            if (map == null) {
                continue;
            }
            map.entrySet().removeIf(entry -> entry.getValue().expired());
            if (map.isEmpty()) {
                boosts.remove(key);
            }
        }
    }

    public String keyOf(CommandSender sender) {
        return sender instanceof Player player ? player.getUniqueId().toString() : GLOBAL;
    }

    public static String targetName(String key) {
        if (GLOBAL.equals(key)) {
            return "tout le serveur";
        }
        try {
            Player online = Bukkit.getPlayer(UUID.fromString(key));
            if (online != null) {
                return online.getName();
            }
        } catch (IllegalArgumentException ignored) {
            // Cle non UUID.
        }
        return key;
    }
}
