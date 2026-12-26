package com.churos.social;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Bukkit;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Module social : signalements, ignorés et messages privés.
 * Les ecritures sont courtes et faites depuis le thread principal.
 */
public final class SocialModule implements Module {

    private final ChurosSMP plugin;
    private final Map<UUID, Long> reportCooldowns = new HashMap<>();
    private final Map<UUID, UUID> lastMessage = new HashMap<>();
    private ReportDao reports;
    private IgnoreDao ignores;

    public SocialModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "social";
    }

    @Override
    public void enable() {
        this.reports = new ReportDao(plugin.db());
        this.ignores = new IgnoreDao(plugin.db());
        Bukkit.getPluginManager().registerEvents(new SocialListener(plugin, this), plugin);

        plugin.command("report", new ReportCommand(plugin, this));
        plugin.command("reports", new ReportsCommand(plugin, this));
        plugin.command("ignore", new IgnoreCommand(plugin, this));
        MessageCommand messages = new MessageCommand(plugin, this);
        plugin.command("msg", messages);
        plugin.command("reply", messages);
    }

    @Override
    public void disable() {
        reportCooldowns.clear();
        lastMessage.clear();
    }

    @Override
    public String status() {
        try {
            return reports == null ? "actif" : reports.openCount() + " report(s) ouvert(s)";
        } catch (RuntimeException e) {
            return "actif";
        }
    }

    public ReportDao reports() {
        return reports;
    }

    public IgnoreDao ignores() {
        return ignores;
    }

    public Map<UUID, Long> reportCooldowns() {
        return reportCooldowns;
    }

    public Map<UUID, UUID> lastMessage() {
        return lastMessage;
    }
}
