package com.nthcore.maintenance;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.util.List;

/** Mode maintenance : bloque les connexions sauf operateurs et liste blanche. */
public final class MaintenanceModule implements Module, Listener {

    private final NTHCore plugin;

    public MaintenanceModule(NTHCore plugin) {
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
    }

    @Override
    public void disable() {
    }

    @Override
    public void reload() {
    }

    @Override
    public String status() {
        return plugin.cfg().main().bool("maintenance.enabled", false) ? "active" : "inactive";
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
