package com.nthcore.core;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;

/** Alerte staff quand le TPS du serveur passe sous un seuil configure. */
public final class TpsAlert {

    private final NTHCore plugin;
    private BukkitTask task;
    private long lastAlert;

    public TpsAlert(NTHCore plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!plugin.cfg().main().bool("performance.tps-alert.enabled", true)) {
            return;
        }
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::check, 100L, 100L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void check() {
        if (!plugin.cfg().main().bool("performance.tps-alert.enabled", true)) {
            return;
        }
        double[] values = Bukkit.getTPS();
        double tps = values.length == 0 ? 20D : Math.min(20D, values[0]);
        double threshold = plugin.cfg().main().dec("performance.tps-alert.threshold", 16.0D);
        if (tps >= threshold) {
            return;
        }
        long now = System.currentTimeMillis();
        long cooldown = Math.max(5, plugin.cfg().main()
                .integer("performance.tps-alert.cooldown-seconds", 60)) * 1000L;
        if (now - lastAlert < cooldown) {
            return;
        }
        lastAlert = now;
        String message = plugin.msg().text("performance.tps-alert",
                "tps", String.format(Locale.ROOT, "%.2f", tps),
                "threshold", String.format(Locale.ROOT, "%.1f", threshold));
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("nthcore.admin") || staff.hasPermission("nthcore.ac.alerts")) {
                staff.sendMessage(message);
            }
        }
        plugin.getServer().getConsoleSender().sendMessage(message);
    }
}
