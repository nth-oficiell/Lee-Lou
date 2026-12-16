package com.nthcore.totem;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Cooldown de totem : affiche le temps avant de pouvoir reutiliser un totem. */
public final class TotemModule implements Module, Listener {

    private final NTHCore plugin;
    private final Map<UUID, Long> until = new ConcurrentHashMap<>();
    private BukkitTask timer;

    public TotemModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "totem";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        timer = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    @Override
    public void disable() {
        if (timer != null) {
            timer.cancel();
        }
        until.clear();
    }

    @Override
    public void reload() {
    }

    @Override
    public String status() {
        return "actif";
    }

    public long cooldownMillis() {
        return Math.max(5, plugin.cfg().main().integer("totem.cooldown-seconds", 60)) * 1000L;
    }

    public long until(UUID uuid) {
        Long stored = until.get(uuid);
        if (stored != null) {
            return stored;
        }
        try {
            long value = Long.parseLong(plugin.prefs().get(uuid, "totem.until", "0"));
            if (value > System.currentTimeMillis()) {
                until.put(uuid, value);
                return value;
            }
        } catch (NumberFormatException ignored) {
            // Valeur absente ou invalide.
        }
        return 0L;
    }

    private void set(UUID uuid, long timestamp) {
        until.put(uuid, timestamp);
        plugin.prefs().set(uuid, "totem.until", String.valueOf(timestamp));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onResurrect(EntityResurrectEvent event) {
        if (event.isCancelled() || !(event.getEntity() instanceof Player player)) {
            return;
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        boolean hasTotem = (main != null && main.getType() == Material.TOTEM_OF_UNDYING)
                || (off != null && off.getType() == Material.TOTEM_OF_UNDYING);
        if (!hasTotem) {
            return;
        }
        long now = System.currentTimeMillis();
        long current = until(player.getUniqueId());
        if (current > now) {
            event.setCancelled(true);
            long seconds = (current - now + 999L) / 1000L;
            plugin.msg().send(player, "totem.cooldown", "time", format(seconds));
            Fx.error(player);
            return;
        }
        long next = now + cooldownMillis();
        set(player.getUniqueId(), next);
        long seconds = cooldownMillis() / 1000L;
        plugin.msg().send(player, "totem.used", "time", format(seconds));
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (UUID uuid : Map.copyOf(until).keySet()) {
            long remaining = until.get(uuid) - now;
            Player player = Bukkit.getPlayer(uuid);
            if (remaining <= 0) {
                until.remove(uuid);
                plugin.prefs().set(uuid, "totem.until", "0");
                if (player != null) {
                    plugin.msg().send(player, "totem.ready");
                    Fx.actionBar(player, com.nthcore.core.Text.color("&aTotem prêt !"));
                }
                continue;
            }
            if (player != null) {
                Fx.actionBar(player, com.nthcore.core.Text.color(
                        "&eTotem &8» &f" + format((remaining + 999L) / 1000L)));
            }
        }
    }

    public static String format(long seconds) {
        long min = seconds / 60L;
        long sec = seconds % 60L;
        return min > 0 ? min + "m " + sec + "s" : sec + "s";
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        until(event.getPlayer().getUniqueId());
    }
}
