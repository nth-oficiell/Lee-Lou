package com.churos.kits;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.entity.Player;

/** Module kits : définitions, permissions, cooldowns et aperçu. */
public final class KitsModule implements Module {

    private final ChurosSMP plugin;
    private KitService service;

    public KitsModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "kits";
    }

    @Override
    public void enable() {
        this.service = new KitService(plugin);
        plugin.command("kit", new KitCommand(plugin, service));
        plugin.command("kit-apercu", new KitMannequinCommand(plugin, service));
    }

    @Override
    public void disable() {
    }

    @Override
    public void reload() {
        if (service != null) {
            service.load();
        }
    }

    @Override
    public String status() {
        return service == null ? "inactif" : service.all().size() + " kits";
    }

    public KitService service() {
        return service;
    }

    public void open(Player player) {
        new KitGui(plugin, service, player).open();
    }

    public void openPreview(Player player, KitDef kit) {
        new KitPreviewGui(plugin, service, player, kit).open();
    }
}
