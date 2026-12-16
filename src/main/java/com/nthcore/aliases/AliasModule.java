package com.nthcore.aliases;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Locale;

/** Alias de commandes configurables dans config.yml (section aliases.map). */
public final class AliasModule implements Module, Listener {

    private final NTHCore plugin;

    public AliasModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "aliases";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void disable() {
    }

    @Override
    public void reload() {
    }

    @Override
    public String status() {
        ConfigurationSection map = plugin.cfg().main().section("aliases.map");
        return (plugin.cfg().main().bool("aliases.enabled", true) ? "actif" : "desactive")
                + ", " + (map == null ? 0 : map.getKeys(false).size()) + " alias";
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!plugin.cfg().main().bool("aliases.enabled", true)) {
            return;
        }
        String message = event.getMessage();
        if (message == null || !message.startsWith("/")) {
            return;
        }
        String body = message.substring(1);
        String label = body;
        String rest = "";
        int space = body.indexOf(' ');
        if (space >= 0) {
            label = body.substring(0, space);
            rest = body.substring(space + 1);
        }
        int namespace = label.indexOf(':');
        if (namespace >= 0) {
            label = label.substring(namespace + 1);
        }
        ConfigurationSection map = plugin.cfg().main().section("aliases.map");
        if (map == null) {
            return;
        }
        String target = map.getString(label.toLowerCase(Locale.ROOT));
        if (target == null || target.isBlank()) {
            return;
        }
        String rewritten = "/" + target.trim() + (rest.isEmpty() ? "" : " " + rest);
        event.setMessage(rewritten);
    }
}
