package com.nthcore.crates;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;

/** Module caisses : definitions, cles, GUI et recompenses. */
public final class CratesModule implements Module {

    private final NTHCore plugin;
    private CrateService service;

    public CratesModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "crates";
    }

    @Override
    public void enable() {
        this.service = new CrateService(plugin);
        this.service.load();
        Bukkit.getPluginManager().registerEvents(service, plugin);
        plugin.command("crate", new CrateCommand(plugin, service));
    }

    @Override
    public void disable() {
        if (service != null) {
            service.shutdown();
        }
    }

    @Override
    public void reload() {
        if (service != null) {
            service.load();
        }
    }

    @Override
    public String status() {
        return service == null ? "inactif" : service.crates().size() + " caisse(s)";
    }
}
