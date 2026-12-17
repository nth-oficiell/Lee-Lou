package com.nthcore.staff;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;

/** Module staff : inventaires, enderchests et vanish. */
public final class StaffModule implements Module {

    private final NTHCore plugin;
    private VanishService vanish;

    public StaffModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "staff";
    }

    @Override
    public void enable() {
        StaffCommand command = new StaffCommand(plugin);
        plugin.command("invsee", command);
        plugin.command("ecsee", command);

        this.vanish = new VanishService(plugin);
        Bukkit.getPluginManager().registerEvents(vanish, plugin);
        plugin.command("vanish", new VanishCommand(plugin, vanish));
        plugin.command("staffmenu", new StaffMenuCommand(plugin));
    }

    @Override
    public void disable() {
        if (vanish != null) {
            vanish.shutdown();
        }
    }

    @Override
    public String status() {
        return "actif" + (vanish == null ? "" : ", vanish pret");
    }

    public VanishService vanish() {
        return vanish;
    }
}
