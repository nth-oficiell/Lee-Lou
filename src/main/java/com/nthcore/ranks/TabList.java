package com.nthcore.ranks;

import com.nthcore.NTHCore;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.UUID;

/** Tab list : noms prefixes, en-tete et pied de page configurables. */
public final class TabList implements Listener {

    private static final String DEFAULT_HEADER = "&8» &b&lMatrix SMP &8«";
    private static final String DEFAULT_FOOTER = "&7{online}&8/&7{max} joueurs &8• &bplay.nth";

    private final NTHCore plugin;
    private final Prefixes prefixes;

    public TabList(NTHCore plugin, Prefixes prefixes) {
        this.plugin = plugin;
        this.prefixes = prefixes;
    }

    public void refreshAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
    }

    public void refresh(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!enabled(player)) {
            player.setPlayerListName(player.getName());
            player.setPlayerListHeaderFooter("", "");
            return;
        }
        String raw = prefixes.raw(player.getUniqueId());
        String name = raw.isEmpty()
                ? player.getName()
                : raw + (raw.endsWith(" ") ? "" : " ") + player.getName();
        player.setPlayerListName(Text.color(limit(name, 16)));
        player.setPlayerListHeaderFooter(
                Text.color(apply(header(), player)),
                Text.color(apply(footer(), player)));
    }

    public boolean enabled(Player player) {
        return plugin.prefs().enabled(player.getUniqueId(), "tab", true);
    }

    /** Bascule l'affichage de la tab list pour ce joueur. */
    public boolean toggle(Player player) {
        boolean value = plugin.prefs().toggle(player.getUniqueId(), "tab", true);
        refresh(player);
        return value;
    }

    public void resetAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setPlayerListName(player.getName());
            player.setPlayerListHeaderFooter("", "");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // Charge le prefixe une fois sur le thread principal, puis rafraichit.
        prefixes.raw(event.getPlayer().getUniqueId());
        refresh(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        plugin.prefs().unload(uuid);
    }

    private String header() {
        return plugin.cfg().main().str("tab.header", DEFAULT_HEADER);
    }

    private String footer() {
        return plugin.cfg().main().str("tab.footer", DEFAULT_FOOTER);
    }

    private String apply(String input, Player player) {
        String prefix = prefixes.raw(player.getUniqueId());
        return input
                .replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("{max}", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("{player}", player.getName())
                .replace("{prefix}", prefix.isEmpty() ? "" : Text.plain(prefix));
    }

    /**
     * Limite la longueur visible a 16 caracteres sans couper un code couleur.
     * Travaille sur la chaine brute (avec &) avant Text.color.
     */
    private String limit(String raw, int max) {
        StringBuilder out = new StringBuilder();
        int visible = 0;
        for (int i = 0; i < raw.length(); i++) {
            char current = raw.charAt(i);
            if (current == '&' && i + 1 < raw.length() && isColorCode(raw.charAt(i + 1))) {
                out.append(current).append(raw.charAt(++i));
                continue;
            }
            if (Character.isISOControl(current)) {
                continue;
            }
            if (visible >= max) {
                break;
            }
            out.append(current);
            visible++;
        }
        return out.toString();
    }

    private boolean isColorCode(char value) {
        return "0123456789abcdefklmnorx".indexOf(Character.toLowerCase(value)) >= 0;
    }
}
