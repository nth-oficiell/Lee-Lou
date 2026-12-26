package com.churos.aliases;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.TabCompleteEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Alias de commandes configurables (aliases.map) et commandes bloquees
 * (aliases.blocked, /bin par defaut) y compris celles des autres plugins.
 */
public final class AliasModule implements Module, Listener {

    private final ChurosSMP plugin;

    public AliasModule(ChurosSMP plugin) {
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
                + ", " + (map == null ? 0 : map.getKeys(false).size()) + " alias"
                + ", " + blockedLabels().size() + " bloquee(s)";
    }

    private List<String> blockedLabels() {
        List<String> raw = plugin.cfg().main().strings("aliases.blocked", List.of("bin"));
        List<String> out = new ArrayList<>();
        for (String value : raw) {
            if (value == null) {
                continue;
            }
            String label = normalize(value);
            if (!label.isBlank()) {
                out.add(label);
            }
        }
        return out;
    }

    private static String normalize(String raw) {
        String label = raw.trim().toLowerCase(Locale.ROOT);
        while (label.startsWith("/")) {
            label = label.substring(1);
        }
        int namespace = label.indexOf(':');
        if (namespace >= 0) {
            label = label.substring(namespace + 1);
        }
        int space = label.indexOf(' ');
        if (space >= 0) {
            label = label.substring(0, space);
        }
        return label;
    }

    private static String labelOf(String body) {
        int space = body.indexOf(' ');
        String label = (space < 0 ? body : body.substring(0, space)).toLowerCase(Locale.ROOT);
        int namespace = label.indexOf(':');
        if (namespace >= 0) {
            label = label.substring(namespace + 1);
        }
        return label;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message == null || !message.startsWith("/")) {
            return;
        }
        String body = message.substring(1);
        String label = labelOf(body);
        if (blockedLabels().contains(label)) {
            event.setCancelled(true);
            plugin.msg().send(event.getPlayer(), "general.blocked-command");
            return;
        }
        if (!plugin.cfg().main().bool("aliases.enabled", true)) {
            return;
        }
        int space = body.indexOf(' ');
        String rest = space < 0 ? "" : body.substring(space + 1);
        ConfigurationSection map = plugin.cfg().main().section("aliases.map");
        if (map == null) {
            return;
        }
        String target = map.getString(label);
        if (target == null || target.isBlank()) {
            return;
        }
        String rewritten = "/" + target.trim() + (rest.isEmpty() ? "" : " " + rest);
        event.setMessage(rewritten);
    }

    /** Retire les commandes bloquees des propositions de tabulation asynchrones. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTabComplete(AsyncTabCompleteEvent event) {
        if (!event.isCommand()) {
            return;
        }
        List<String> filtered = filterTab(event.getBuffer(), event.getCompletions());
        if (filtered != null) {
            event.setCompletions(filtered);
        }
    }

    /** Retire les commandes bloquees des propositions de tabulation synchrones. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSyncTabComplete(TabCompleteEvent event) {
        if (!event.isCommand()) {
            return;
        }
        List<String> filtered = filterTab(event.getBuffer(), event.getCompletions());
        if (filtered != null) {
            event.setCompletions(filtered);
        }
    }

    /** Retire les commandes bloquees des suggestions Brigadier envoyees au joueur. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSendSuggestions(AsyncPlayerSendSuggestionsEvent event) {
        Suggestions suggestions = event.getSuggestions();
        String buffer = event.getBuffer();
        if (suggestions == null || buffer == null || suggestions.isEmpty()) {
            return;
        }
        String body = buffer.startsWith("/") ? buffer.substring(1) : buffer;
        if (body.indexOf(' ') >= 0) {
            return;
        }
        List<String> blocked = blockedLabels();
        if (blocked.isEmpty()) {
            return;
        }
        List<Suggestion> kept = new ArrayList<>(suggestions.getList().size());
        boolean removed = false;
        for (Suggestion suggestion : suggestions.getList()) {
            if (blocked.contains(normalize(suggestion.getText()))) {
                removed = true;
                continue;
            }
            kept.add(suggestion);
        }
        if (removed) {
            event.setSuggestions(new Suggestions(suggestions.getRange(), kept));
        }
    }

    /** Retourne la liste sans les commandes bloquees, ou null si rien n'est retire. */
    private List<String> filterTab(String buffer, List<String> completions) {
        if (buffer == null || completions == null || completions.isEmpty()) {
            return null;
        }
        String body = buffer.startsWith("/") ? buffer.substring(1) : buffer;
        if (body.indexOf(' ') >= 0) {
            return null;
        }
        List<String> blocked = blockedLabels();
        if (blocked.isEmpty()) {
            return null;
        }
        List<String> filtered = new ArrayList<>(completions.size());
        boolean removed = false;
        for (String completion : completions) {
            if (completion == null) {
                continue;
            }
            String candidate = normalize(completion);
            if (blocked.contains(candidate)) {
                removed = true;
                continue;
            }
            filtered.add(completion);
        }
        return removed ? filtered : null;
    }
}
