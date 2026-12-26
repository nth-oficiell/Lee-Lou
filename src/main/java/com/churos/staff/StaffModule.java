package com.churos.staff;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Module staff : inventaires, enderchests et vanish. */
public final class StaffModule implements Module {

    private final ChurosSMP plugin;
    private VanishService vanish;

    public StaffModule(ChurosSMP plugin) {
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

    /** Nombre de joueurs visibles par ce spectateur (les joueurs en vanish qu'il ne voit pas sont exclus). */
    public int visibleOnline(Player viewer) {
        return vanish == null ? Bukkit.getOnlinePlayers().size() : vanish.visibleOnlineCount(viewer);
    }
}
