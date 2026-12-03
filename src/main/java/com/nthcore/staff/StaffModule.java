package com.nthcore.staff;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;

/** Module staff : consultation securisee des inventaires et enderchests. */
public final class StaffModule implements Module {

    private final NTHCore plugin;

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
    }

    @Override
    public void disable() {
    }
}
