package com.nthcore.rewards;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Recompense quotidienne avec serie de connexions. */
public final class DailyService {

    private final NTHCore plugin;

    public DailyService(NTHCore plugin) {
        this.plugin = plugin;
        migrateConfig();
    }

    /** Reequilibre une seule fois rewards.yml : montant quotidien /20. */
    private void migrateConfig() {
        Conf conf = plugin.cfg().rewards();
        if (conf.integer("rewards-version", 1) >= 2) {
            return;
        }
        double base = conf.dec("daily.base-amount", 1000D);
        double target = base >= 50_000D ? base / 20D : 50_000D;
        conf.raw().set("daily.base-amount", Math.round(target * 100D) / 100D);
        conf.raw().set("rewards-version", 2);
        conf.save();
        plugin.getLogger().info("Recompenses : montant quotidien reechelonne (economie /20).");
    }

    public long cooldownMillis() {
        return Math.max(1, plugin.cfg().rewards().integer("daily.cooldown-hours", 24)) * 3_600_000L;
    }

    public long remaining(Player player) {
        var state = plugin.progress().daily(player.getUniqueId());
        if (state.lastClaim() <= 0) {
            return 0L;
        }
        return Math.max(0L, state.lastClaim() + cooldownMillis() - System.currentTimeMillis());
    }

    public boolean available(Player player) {
        return remaining(player) <= 0;
    }

    /** Serie que le joueur obtiendrait s'il reclame maintenant. */
    public int nextStreak(Player player) {
        var state = plugin.progress().daily(player.getUniqueId());
        if (state.lastClaim() <= 0) {
            return 1;
        }
        long resetAfter = Math.max(1, plugin.cfg().rewards().integer("daily.reset-after-hours", 48)) * 3_600_000L;
        boolean continued = System.currentTimeMillis() - state.lastClaim() <= resetAfter;
        return continued ? state.streak() + 1 : 1;
    }

    public int bonusPercent(int streak) {
        int per = plugin.cfg().rewards().integer("daily.streak-bonus-percent", 10);
        int max = plugin.cfg().rewards().integer("daily.max-streak-bonus", 100);
        return Math.max(0, Math.min(max, per * Math.max(0, streak - 1)));
    }

    public long amountFor(int streak) {
        long base = Math.max(0L, plugin.cfg().rewards().money("daily.base-amount", "50000"));
        return base + Math.round(base * (bonusPercent(streak) / 100D));
    }

    public List<ItemStack> items() {
        List<ItemStack> out = new ArrayList<>();
        for (Map<?, ?> map : plugin.cfg().rewards().maps("daily.items")) {
            Object raw = map.get("material");
            Material material = raw == null ? null : Material.matchMaterial(String.valueOf(raw));
            if (material == null) {
                continue;
            }
            int amount = map.get("amount") instanceof Number number ? number.intValue() : 1;
            String name = map.get("name") == null ? null : String.valueOf(map.get("name"));
            out.add(Items.plain(material, name, null, amount));
        }
        return out;
    }

    public boolean claim(Player player) {
        long remaining = remaining(player);
        if (remaining > 0) {
            plugin.msg().send(player, "rewards.daily.already", "time", Text.duration(remaining));
            com.nthcore.core.Fx.error(player);
            return false;
        }
        int streak = nextStreak(player);
        long money = amountFor(streak);
        long xp = Math.max(0, plugin.cfg().rewards().integer("daily.xp", 50));
        plugin.progress().saveDaily(player.getUniqueId(), System.currentTimeMillis(), streak);
        plugin.economy().deposit(player.getUniqueId(), money);
        if (xp > 0) {
            plugin.economy().addXp(player.getUniqueId(), xp);
        }
        for (ItemStack item : items()) {
            Items.give(player, item);
        }
        plugin.msg().send(player, "rewards.daily.claimed",
                "amount", Text.money(money), "xp", xp, "streak", streak);
        com.nthcore.core.Fx.success(player);
        com.nthcore.core.Fx.title(player, "&6&lRécompense quotidienne", "&eSérie : &f" + streak + " jour(s)",
                10, 40, 10);
        return true;
    }
}
