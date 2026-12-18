package com.nthcore.rewards;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import com.nthcore.storage.StorageException;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Calendrier de l'Avent : 24 cases, une par jour de decembre.
 * Une case est deverrouillee a partir de sa date et ne peut etre
 * reclamee qu'une seule fois (contrainte SQL + verrou memoire).
 */
public final class CalendarService {

    private final NTHCore plugin;
    private final Object lock = new Object();
    private final Map<Integer, DayReward> cache = new HashMap<>();

    public CalendarService(NTHCore plugin) {
        this.plugin = plugin;
        migrateConfig();
        reload();
    }

    /** Reequilibre une seule fois calendar.yml : montants /20. */
    private void migrateConfig() {
        Conf conf = plugin.cfg().calendar();
        if (conf.integer("calendar-version", 1) >= 2) {
            return;
        }
        boolean changed = false;
        for (int day = 1; day <= 24; day++) {
            String path = "days." + day + ".money";
            if (!conf.has(path)) {
                continue;
            }
            double value = conf.dec(path, 0D);
            if (value <= 0D) {
                continue;
            }
            // Ancien fichier d'origine (250..5000) : x5 = echelle /20 du calendrier x100.
            double target = value < 10_000D ? value * 5D : value / 20D;
            conf.raw().set(path, Math.round(target * 100D) / 100D);
            changed = true;
        }
        conf.raw().set("calendar-version", 2);
        conf.save();
        if (changed) {
            plugin.getLogger().info("Calendrier : montants reechelonnes (economie /20).");
        }
    }

    public void reload() {
        synchronized (lock) {
            cache.clear();
            for (int day = 1; day <= 24; day++) {
                String path = "days." + day;
                if (!plugin.cfg().calendar().has(path)) {
                    continue;
                }
                List<ItemStack> items = new ArrayList<>();
                for (Map<?, ?> map : plugin.cfg().calendar().maps(path + ".items")) {
                    Object raw = map.get("material");
                    Material material = raw == null ? null : Material.matchMaterial(String.valueOf(raw));
                    if (material == null) {
                        continue;
                    }
                    int amount = map.get("amount") instanceof Number number ? number.intValue() : 1;
                    String name = map.get("name") == null ? null : String.valueOf(map.get("name"));
                    items.add(Items.plain(material, name, null, Math.max(1, amount)));
                }
                cache.put(day, new DayReward(
                        day,
                        plugin.cfg().calendar().money(path + ".money", "0"),
                        plugin.cfg().calendar().integer(path + ".xp", 0),
                        plugin.cfg().calendar().bool(path + ".special", day == 24),
                        plugin.cfg().calendar().bool(path + ".broadcast", false),
                        plugin.cfg().calendar().str(path + ".message", ""),
                        List.copyOf(items)));
            }
        }
    }

    public record DayReward(int day, long money, long xp, boolean special, boolean broadcast,
                            String message, List<ItemStack> items) {
        public int itemCount() {
            return items.size();
        }
    }

    public int configuredYear() {
        return plugin.cfg().calendar().integer("year", LocalDate.now().getYear());
    }

    public int configuredMonth() {
        return plugin.cfg().calendar().integer("month", 12);
    }

    public boolean testMode() {
        return plugin.cfg().calendar().bool("test-mode", false)
                && plugin.cfg().calendar().integer("test-day", 0) > 0;
    }

    public int testDay() {
        return Math.max(0, Math.min(24, plugin.cfg().calendar().integer("test-day", 0)));
    }

    /**
     * Dernier jour deverrouille. En mode test, le jour simule.
     * Hors decembre (ou apres), toutes les cases sont ouvertes.
     */
    public int unlockedDay() {
        if (testMode()) {
            return testDay();
        }
        LocalDate now = LocalDate.now();
        YearMonth expected = YearMonth.of(configuredYear(), configuredMonth());
        YearMonth current = YearMonth.from(now);
        if (current.isBefore(expected)) {
            return 0;
        }
        if (current.equals(expected)) {
            return Math.min(24, now.getDayOfMonth());
        }
        return 24;
    }

    public boolean exists(int day) {
        return day >= 1 && day <= 24 && cache.containsKey(day);
    }

    public DayReward reward(int day) {
        return cache.get(day);
    }

    public boolean isSpecial(int day) {
        DayReward reward = cache.get(day);
        return reward != null && reward.special();
    }

    public Set<Integer> claimed(UUID uuid) {
        return new HashSet<>(plugin.progress().calendarClaims(uuid, configuredYear()));
    }

    public int claimedCount(UUID uuid) {
        return plugin.progress().calendarClaims(uuid, configuredYear()).size();
    }

    /** Tente de recuperer une case. Messages et effets sont envoyes ici. */
    public boolean claim(Player player, int day) {
        if (!exists(day)) {
            plugin.msg().send(player, "calendar.not-available");
            return false;
        }
        if (day > unlockedDay()) {
            plugin.msg().send(player, "calendar.locked");
            return false;
        }
        synchronized (lock) {
            if (claimed(player.getUniqueId()).contains(day)) {
                plugin.msg().send(player, "calendar.already");
                return false;
            }
            try {
                if (!plugin.progress().claimCalendar(player.getUniqueId(), configuredYear(), day)) {
                    plugin.msg().send(player, "calendar.already");
                    return false;
                }
            } catch (StorageException duplicate) {
                // Contrainte (uuid, day) : la case a deja ete prise.
                plugin.msg().send(player, "calendar.already");
                return false;
            }
            DayReward reward = cache.get(day);
            if (reward == null) {
                return false;
            }
            if (reward.money() > 0) {
                plugin.economy().deposit(player.getUniqueId(), reward.money());
            }
            if (reward.xp() > 0) {
                plugin.economy().addXp(player.getUniqueId(), reward.xp());
            }
            if (!reward.items().isEmpty()) {
                Items.give(player, reward.items());
            }
            plugin.msg().send(player, "calendar.claimed",
                    "day", day,
                    "reward", describe(reward));
            if (!reward.message().isBlank()) {
                plugin.msg().sendRaw(player, reward.message());
            }
            effects(player, reward);
            if ((reward.special() || reward.broadcast())
                    && plugin.cfg().calendar().bool("broadcast-final", true)) {
                Bukkit.broadcastMessage(plugin.msg().prefix() + plugin.msg().text("calendar.final-broadcast",
                        "player", player.getName()));
            }
            return true;
        }
    }

    private void effects(Player player, DayReward reward) {
        com.nthcore.core.Fx.success(player);
        if (reward.special()) {
            com.nthcore.core.Fx.title(player, "&6&lJoyeux Noël !", "&eRécompense spéciale du 24", 10, 60, 20);
            com.nthcore.core.Fx.play(player, org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.0f);
        } else {
            com.nthcore.core.Fx.title(player, "&c&lCase " + reward.day(), "&e" + Text.plain(describe(reward)),
                    10, 40, 10);
        }
    }

    public static String describe(DayReward reward) {
        return RewardsModule.describe(reward.money(), reward.xp(), reward.itemCount());
    }

    /** Active ou desactive le mode test et enregistre calendar.yml. */
    public void setTest(boolean enabled, int day) {
        plugin.cfg().calendar().raw().set("test-mode", enabled);
        plugin.cfg().calendar().raw().set("test-day", enabled ? day : 0);
        plugin.cfg().calendar().save();
        plugin.cfg().calendar().reload();
        reload();
    }

    public List<DayReward> all() {
        List<DayReward> out = new ArrayList<>();
        for (int day = 1; day <= 24; day++) {
            DayReward reward = cache.get(day);
            if (reward != null) {
                out.add(reward);
            }
        }
        return out;
    }
}
