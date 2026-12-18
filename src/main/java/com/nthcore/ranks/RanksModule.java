package com.nthcore.ranks;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Module de personnalisation : prefixes SQL, chat, tab list et sidebar. */
public final class RanksModule implements Module {

    private final NTHCore plugin;
    private Prefixes prefixes;
    private TabList tab;
    private Sidebar sidebar;

    public RanksModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "ranks";
    }

    @Override
    public void enable() {
        this.prefixes = new Prefixes(plugin);
        com.nthcore.roles.RolesModule roles = plugin.modules().get("roles", com.nthcore.roles.RolesModule.class);
        if (roles != null) {
            prefixes.fallback(roles::prefixRaw);
        }
        this.tab = new TabList(plugin, prefixes);
        this.sidebar = new Sidebar(plugin, prefixes);

        Bukkit.getPluginManager().registerEvents(new ChatFormat(prefixes), plugin);
        Bukkit.getPluginManager().registerEvents(tab, plugin);
        Bukkit.getPluginManager().registerEvents(sidebar, plugin);

        plugin.command("prefix", new PrefixCommand(plugin, prefixes));
        ToggleCommand toggle = new ToggleCommand(plugin, tab, sidebar);
        plugin.command("tab", toggle);
        plugin.command("scoreboard", toggle);

        plugin.timer(tab::refreshAll, 20L, 20L);
        plugin.timer(sidebar::refreshAll, 20L, 20L);
        tab.refreshAll();
        sidebar.refreshAll();
    }

    @Override
    public void disable() {
        if (tab != null) {
            tab.resetAll();
        }
        if (sidebar != null) {
            sidebar.resetAll();
        }
    }

    @Override
    public void reload() {
        if (tab != null) {
            tab.refreshAll();
        }
        if (sidebar != null) {
            sidebar.refreshAll();
        }
    }

    @Override
    public String status() {
        return prefixes == null ? "inactif" : prefixes.size() + " prefixe(s)";
    }

    public Prefixes prefixes() {
        return prefixes;
    }

    /** Met a jour le nom d'un joueur dans la tab list (apres un changement de prefixe, titre ou nick). */
    public void refreshTab(Player player) {
        if (tab != null) {
            tab.refreshName(player);
        }
    }
}
