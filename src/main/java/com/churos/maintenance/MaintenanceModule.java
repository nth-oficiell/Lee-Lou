package com.churos.maintenance;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

/** Mode maintenance : bloque les connexions sauf operateurs et liste blanche. */
public final class MaintenanceModule implements Module, Listener {

    private final ChurosSMP plugin;
    private BukkitTask scheduleTask;
    private long scheduledAt;
    private long lastWarningStage = -1;

    public MaintenanceModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "maintenance";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("maintenance", new MaintenanceCommand(plugin));
        plugin.command("maintenance-planifiee", new MaintenanceScheduleCommand(plugin, this));
        scheduledAt = plugin.cfg().main().lng("maintenance.scheduled-at", 0L);
        scheduleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickSchedule, 20L, 20L);
    }

    @Override
    public void disable() {
        if (scheduleTask != null) {
            scheduleTask.cancel();
            scheduleTask = null;
        }
    }

    @Override
    public void reload() {
        scheduledAt = plugin.cfg().main().lng("maintenance.scheduled-at", 0L);
    }

    @Override
    public String status() {
        return (plugin.cfg().main().bool("maintenance.enabled", false) ? "active" : "inactive")
                + (scheduledAt > 0 ? ", planifiee" : "");
    }

    // ------------------------------------------------------ maintenance planifiee

    public long scheduledAt() {
        return scheduledAt;
    }

    public void schedule(long epochMillis) {
        scheduledAt = Math.max(0L, epochMillis);
        lastWarningStage = -1;
        plugin.cfg().main().raw().set("maintenance.scheduled-at", scheduledAt);
        plugin.cfg().main().save();
    }

    public void cancelSchedule() {
        scheduledAt = 0L;
        lastWarningStage = -1;
        plugin.cfg().main().raw().set("maintenance.scheduled-at", 0L);
        plugin.cfg().main().save();
    }

    public void setEnabled(boolean enabled) {
        plugin.cfg().main().raw().set("maintenance.enabled", enabled);
        plugin.cfg().main().save();
    }

    private void tickSchedule() {
        if (scheduledAt <= 0) {
            return;
        }
        long left = scheduledAt - System.currentTimeMillis();
        if (left <= 0) {
            cancelSchedule();
            if (!plugin.cfg().main().bool("maintenance.enabled", false)) {
                setEnabled(true);
            }
            plugin.msg().broadcast("maintenance.schedule-started");
            return;
        }
        long stage = left <= 10_000L ? 10L : left <= 60_000L ? 60L : left <= 300_000L ? 300L : 0L;
        if (stage > 0L && stage != lastWarningStage) {
            lastWarningStage = stage;
            plugin.msg().broadcast("maintenance.schedule-warning", "time", Text.duration(left));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (!plugin.cfg().main().bool("maintenance.enabled", false)) {
            return;
        }
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return;
        }
        if (Bukkit.getOfflinePlayer(event.getUniqueId()).isOp()) {
            return;
        }
        List<String> whitelist = plugin.cfg().main().strings("maintenance.whitelist", List.of());
        for (String allowed : whitelist) {
            if (allowed != null && allowed.equalsIgnoreCase(event.getName())) {
                return;
            }
        }
        String message = plugin.cfg().main().str("maintenance.message",
                "&cLe serveur est en maintenance. Reviens plus tard !");
        event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, Text.color(message));
    }
}
