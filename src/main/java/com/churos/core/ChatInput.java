package com.churos.core;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Saisie de texte dans le chat (montant, prix, nom de home...).
 * La reponse est traitee sur le thread principal, jamais sur le thread de chat.
 */
public final class ChatInput implements Listener {

    private final ChurosSMP plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public ChatInput(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    private record Pending(Consumer<String> callback, long expiresAt) {
    }

    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void ask(Player player, String prompt, Consumer<String> callback) {
        if (player == null) {
            return;
        }
        pending.put(player.getUniqueId(), new Pending(callback, System.currentTimeMillis() + 60_000L));
        player.closeInventory();
        plugin.msg().send(player, "general.input.prompt", "prompt", Text.color(prompt));
    }

    public void askMoney(Player player, String prompt, Consumer<Long> callback, Consumer<String> onError) {
        ask(player, prompt, input -> {
            try {
                long cents = Text.parseMoney(input);
                if (cents <= 0) {
                    throw new NumberFormatException("montant nul");
                }
                callback.accept(cents);
            } catch (NumberFormatException e) {
                onError.accept(input);
            }
        });
    }

    public boolean waiting(Player player) {
        return pending.containsKey(player.getUniqueId());
    }

    public void cancel(Player player) {
        pending.remove(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        Pending request = pending.get(uuid);
        if (request == null) {
            return;
        }
        pending.remove(uuid);
        event.setCancelled(true);
        String message = event.getMessage().trim();
        if (message.equalsIgnoreCase("annuler") || message.equalsIgnoreCase("cancel")) {
            plugin.sync(() -> plugin.msg().send(event.getPlayer(), "general.input.cancelled"));
            return;
        }
        if (System.currentTimeMillis() > request.expiresAt()) {
            plugin.sync(() -> plugin.msg().send(event.getPlayer(), "general.input.expired"));
            return;
        }
        plugin.sync(() -> {
            if (event.getPlayer().isOnline()) {
                request.callback().accept(message);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
