package com.churos.ranks;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Module de personnalisation : prefixes SQL, chat, tab list et sidebar. */
public final class RanksModule implements Module {

    private final ChurosSMP plugin;
    private Prefixes prefixes;
    private TabList tab;
    private Sidebar sidebar;
    private Nametags nametags;

    public RanksModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "ranks";
    }

    @Override
    public void enable() {
        this.prefixes = new Prefixes(plugin);
        com.churos.roles.RolesModule roles = plugin.modules().get("roles", com.churos.roles.RolesModule.class);
        if (roles != null) {
            prefixes.fallback(roles::prefixRaw);
        }
        this.tab = new TabList(plugin, prefixes);
        this.sidebar = new Sidebar(plugin, prefixes);
        this.nametags = new Nametags(plugin);

        Bukkit.getPluginManager().registerEvents(new ChatFormat(prefixes), plugin);
        Bukkit.getPluginManager().registerEvents(tab, plugin);
        Bukkit.getPluginManager().registerEvents(sidebar, plugin);
        Bukkit.getPluginManager().registerEvents(nametags, plugin);

        plugin.command("prefix", new PrefixCommand(plugin, prefixes));
        ToggleCommand toggle = new ToggleCommand(plugin, tab, sidebar);
        plugin.command("tab", toggle);
        plugin.command("scoreboard", toggle);

        plugin.timer(tab::refreshAll, 20L, 20L);
        plugin.timer(sidebar::refreshAll, 20L, 20L);
        plugin.timer(nametags::refreshAll, 20L, 20L);
        tab.refreshAll();
        sidebar.refreshAll();
        nametags.refreshAll();
    }

    @Override
    public void disable() {
        if (tab != null) {
            tab.resetAll();
        }
        if (sidebar != null) {
            sidebar.resetAll();
        }
        if (nametags != null) {
            nametags.resetAll();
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
        if (nametags != null) {
            nametags.refreshAll();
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
