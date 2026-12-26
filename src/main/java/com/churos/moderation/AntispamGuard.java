package com.churos.moderation;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Filtre anti-spam : repetition, messages trop rapides et majuscules excessives. */
public final class AntispamGuard implements Listener {

    private final ChurosSMP plugin;
    private final Map<UUID, Long> lastAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastContentAt = new ConcurrentHashMap<>();
    private final Map<UUID, String> lastContent = new ConcurrentHashMap<>();

    public AntispamGuard(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!plugin.cfg().main().bool("antispam.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (player.hasPermission("churos.antispam.bypass")) {
            return;
        }
        UUID uuid = player.getUniqueId();
        String message = event.getMessage() == null ? "" : event.getMessage();
        String normalized = message.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        long now = System.currentTimeMillis();

        long interval = Math.max(0L, plugin.cfg().main().integer("antispam.interval-ms", 1500));
        Long last = lastAt.get(uuid);
        if (last != null && interval > 0 && now - last < interval) {
            block(event, player, "antispam.too-fast");
            return;
        }
        long window = Math.max(0L, plugin.cfg().main().integer("antispam.repeat-window-seconds", 30)) * 1000L;
        if (window > 0 && normalized.equals(lastContent.get(uuid))
                && now - lastContentAt.getOrDefault(uuid, 0L) < window) {
            block(event, player, "antispam.repeat");
            return;
        }
        int minLength = Math.max(1, plugin.cfg().main().integer("antispam.min-caps-length", 8));
        int maxPercent = Math.max(1, plugin.cfg().main().integer("antispam.max-caps-percent", 70));
        int letters = 0;
        int upper = 0;
        for (int i = 0; i < message.length(); i++) {
            char c = message.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (Character.isUpperCase(c)) {
                    upper++;
                }
            }
        }
        if (letters >= minLength && upper * 100 / letters >= maxPercent) {
            block(event, player, "antispam.caps");
            return;
        }
        lastAt.put(uuid, now);
        lastContent.put(uuid, normalized);
        lastContentAt.put(uuid, now);
    }

    private void block(AsyncPlayerChatEvent event, Player player, String key) {
        event.setCancelled(true);
        plugin.sync(() -> {
            if (player.isOnline()) {
                plugin.msg().send(player, key);
                Fx.error(player);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        lastAt.remove(uuid);
        lastContent.remove(uuid);
        lastContentAt.remove(uuid);
    }
}
