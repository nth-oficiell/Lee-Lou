package com.nthcore.ranks;

import com.nthcore.NTHCore;
import com.nthcore.core.Text;
import com.nthcore.profile.ProfileModule;
import com.nthcore.roles.RolesModule;
import com.nthcore.staff.StaffModule;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Tab list : en-tete et pied multi-lignes configurables, noms prefixes avec
 * role, titre et pseudo. Les noms sont communs a tous les joueurs ; le
 * basculement personnel /tab ne coupe que l'en-tete et le pied du joueur.
 */
public final class TabList implements Listener {

    private final NTHCore plugin;
    private final Prefixes prefixes;
    private final String defaultHeader;
    private final String defaultFooter;
    private final Map<UUID, String> lastNames = new HashMap<>();
    private final Map<UUID, String> lastHeaders = new HashMap<>();
    private final Map<UUID, String> lastFooters = new HashMap<>();

    public TabList(NTHCore plugin, Prefixes prefixes) {
        this.plugin = plugin;
        this.prefixes = prefixes;
        YamlConfiguration defaults = plugin.cfg().bundledConfigDefaults();
        this.defaultHeader = joinLines(defaults, "tab.header", "&8» &b&lMatrix SMP &8«");
        this.defaultFooter = joinLines(defaults, "tab.footer", "&7{online}&8/&7{max} joueurs &8• &bMatrix SMP");
    }

    private static String joinLines(YamlConfiguration yaml, String path, String fallback) {
        if (yaml == null || !yaml.contains(path)) {
            return fallback;
        }
        List<String> lines = yaml.getStringList(path);
        if (!lines.isEmpty()) {
            return String.join("\n", lines);
        }
        String single = yaml.getString(path);
        return single == null ? fallback : single;
    }

    public void refreshAll() {
        List<? extends Player> online = List.copyOf(Bukkit.getOnlinePlayers());
        if (online.isEmpty()) {
            return;
        }
        for (Player player : online) {
            refreshName(player);
        }
        for (Player viewer : online) {
            refreshViewer(viewer);
        }
    }

    /** Rafraichit le nom de ce joueur dans la tab list (visible par tous). */
    public void refreshName(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String colored = coloredName(player);
        UUID uuid = player.getUniqueId();
        if (colored.equals(lastNames.get(uuid)) && !wasReset(player, colored)) {
            return;
        }
        player.setPlayerListName(colored);
        lastNames.put(uuid, colored);
    }

    /** Vrai si le nom de la tab list a ete remis au pseudo brut (respawn, autre plugin). */
    private static boolean wasReset(Player player, String desired) {
        if (desired.equals(player.getName())) {
            return false;
        }
        String current = player.getPlayerListName();
        return current == null || current.equals(player.getName());
    }

    /** Rafraichit l'en-tete et le pied de la tab list de ce joueur. */
    public void refreshViewer(Player viewer) {
        if (viewer == null || !viewer.isOnline()) {
            return;
        }
        UUID uuid = viewer.getUniqueId();
        if (!enabled(viewer)) {
            String previousHeader = lastHeaders.put(uuid, "");
            String previousFooter = lastFooters.put(uuid, "");
            if (!"".equals(previousHeader) || !"".equals(previousFooter)) {
                viewer.setPlayerListHeaderFooter("", "");
            }
            return;
        }
        String header = Text.color(apply(headerRaw(), viewer));
        String footer = Text.color(apply(footerRaw(), viewer));
        if (header.equals(lastHeaders.get(uuid)) && footer.equals(lastFooters.get(uuid))) {
            return;
        }
        viewer.setPlayerListHeaderFooter(header, footer);
        lastHeaders.put(uuid, header);
        lastFooters.put(uuid, footer);
    }

    public boolean enabled(Player player) {
        return plugin.prefs().enabled(player.getUniqueId(), "tab", true);
    }

    /** Bascule l'en-tete et le pied de la tab list pour ce joueur. */
    public boolean toggle(Player player) {
        boolean value = plugin.prefs().toggle(player.getUniqueId(), "tab", true);
        refreshViewer(player);
        return value;
    }

    public void resetAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setPlayerListName(player.getName());
            player.setPlayerListHeaderFooter("", "");
        }
        lastNames.clear();
        lastHeaders.clear();
        lastFooters.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Charge le prefixe une fois sur le thread principal, puis rafraichit.
        prefixes.raw(player.getUniqueId());
        refreshName(player);
        refreshViewer(player);
        // Le nombre de joueurs affiche change pour tout le monde.
        plugin.later(this::refreshAll, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        lastNames.remove(uuid);
        lastHeaders.remove(uuid);
        lastFooters.remove(uuid);
        plugin.prefs().unload(uuid);
        plugin.later(this::refreshAll, 1L);
    }

    // --------------------------------------------------------------- affichage

    /** Nom complet colore : prefixe (role ou /prefix) + titre + pseudo/nick. */
    private String coloredName(Player player) {
        String prefix = prefixes.raw(player.getUniqueId());
        String identity = profileRaw(player);
        StringBuilder raw = new StringBuilder();
        if (prefix != null && !prefix.isEmpty()) {
            raw.append(prefix);
            if (!prefix.endsWith(" ")) {
                raw.append(' ');
            }
        }
        raw.append(identity);
        String colored = Text.color(raw.toString());
        int max = plugin.cfg().main().integer("tab.max-name-length", 64);
        if (max > 0) {
            colored = truncateColored(colored, max);
        }
        return colored.isEmpty() ? player.getName() : colored;
    }

    /** Titre + pseudo/nick du profil, avec codes couleur & (sans prefixe de role). */
    private String profileRaw(Player player) {
        ProfileModule profile = plugin.modules() == null ? null
                : plugin.modules().get("profile", ProfileModule.class);
        if (profile != null) {
            String display = profile.rawDisplayName(player);
            if (display != null && !display.isEmpty()) {
                return display;
            }
        }
        return player.getName();
    }

    private String apply(String input, Player viewer) {
        String prefix = prefixes.raw(viewer.getUniqueId());
        return input
                .replace("{online}", String.valueOf(visibleOnline(viewer)))
                .replace("{max}", String.valueOf(Bukkit.getMaxPlayers()))
                .replace("{player}", viewer.getName())
                .replace("{display}", Text.plain(profileRaw(viewer)))
                .replace("{prefix}", prefix == null || prefix.isEmpty() ? "" : Text.plain(prefix))
                .replace("{role}", roleRaw(viewer))
                .replace("{ping}", String.valueOf(Math.max(0, viewer.getPing())))
                .replace("{world}", viewer.getWorld() == null ? "" : viewer.getWorld().getName())
                .replace("{tps}", tps())
                .replace("{money}", Text.money(plugin.economy().balance(viewer.getUniqueId())));
    }

    /** Prefixe colore du role principal (ou "Joueur" si aucun role). */
    private String roleRaw(Player player) {
        RolesModule roles = plugin.modules() == null ? null
                : plugin.modules().get("roles", RolesModule.class);
        if (roles != null) {
            RolesModule.RoleDef def = roles.primaryRole(player.getUniqueId());
            if (def != null && def.prefix() != null && !def.prefix().isBlank()) {
                return def.prefix();
            }
        }
        return "&7Joueur";
    }

    /** Nombre de joueurs visibles par ce spectateur (les joueurs en vanish sont exclus). */
    private int visibleOnline(Player viewer) {
        StaffModule staff = plugin.modules() == null ? null
                : plugin.modules().get("staff", StaffModule.class);
        return staff == null ? Bukkit.getOnlinePlayers().size() : staff.visibleOnline(viewer);
    }

    private static String tps() {
        try {
            double[] values = Bukkit.getTPS();
            double value = values.length == 0 ? 20.0D : Math.max(0.0D, Math.min(20.0D, values[0]));
            return String.format(Locale.ROOT, "%.1f", value);
        } catch (RuntimeException e) {
            return "20.0";
        }
    }

    private String headerRaw() {
        return configText("tab.header", defaultHeader);
    }

    private String footerRaw() {
        return configText("tab.footer", defaultFooter);
    }

    /** Lit un texte de config : liste de lignes (YAML) ou chaine simple. */
    private String configText(String path, String fallback) {
        var conf = plugin.cfg().main();
        if (!conf.has(path)) {
            return fallback;
        }
        Object value = conf.raw().get(path);
        if (value instanceof List<?> lines) {
            List<String> out = new ArrayList<>(lines.size());
            for (Object line : lines) {
                out.add(line == null ? "" : String.valueOf(line));
            }
            return String.join("\n", out);
        }
        String single = conf.str(path, fallback);
        return single == null ? fallback : single;
    }

    /**
     * Coupe une chaine coloree (codes §, §x hexadecimaux compris) a un nombre
     * de caracteres visibles, sans casser un code couleur ni un surrogate.
     */
    static String truncateColored(String input, int maxVisible) {
        if (input == null || maxVisible <= 0) {
            return input;
        }
        StringBuilder out = new StringBuilder();
        int visible = 0;
        int index = 0;
        while (index < input.length()) {
            char current = input.charAt(index);
            if (current == '§' && index + 1 < input.length()) {
                char code = Character.toLowerCase(input.charAt(index + 1));
                if (code == 'x' && hasHexSequence(input, index)) {
                    out.append(input, index, index + 14);
                    index += 14;
                    continue;
                }
                if ("0123456789abcdefklmnor".indexOf(code) >= 0) {
                    out.append(current).append(input.charAt(index + 1));
                    index += 2;
                    continue;
                }
            }
            if (visible >= maxVisible) {
                break;
            }
            int codePoint = input.codePointAt(index);
            int length = Character.charCount(codePoint);
            out.append(input, index, index + length);
            index += length;
            visible++;
        }
        return out.toString();
    }

    /** Verifie une sequence §x§R§R§G§G§B§B (14 caracteres) a partir de start. */
    private static boolean hasHexSequence(String input, int start) {
        if (start + 14 > input.length()) {
            return false;
        }
        if (Character.toLowerCase(input.charAt(start + 1)) != 'x') {
            return false;
        }
        for (int offset = 2; offset < 14; offset += 2) {
            if (input.charAt(start + offset) != '§') {
                return false;
            }
            if (Character.digit(input.charAt(start + offset + 1), 16) < 0) {
                return false;
            }
        }
        return true;
    }
}
