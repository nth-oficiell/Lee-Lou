package com.churos.social;

import com.churos.ChurosSMP;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Retire les destinataires qui ignorent l'auteur du message. */
public final class SocialListener implements Listener {

    private final ChurosSMP plugin;
    private final SocialModule module;

    public SocialListener(ChurosSMP plugin, SocialModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player sender = event.getPlayer();
        event.getRecipients().removeIf(recipient ->
                !recipient.equals(sender)
                        && module.ignores().ignores(recipient.getUniqueId(), sender.getUniqueId()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        module.reportCooldowns().remove(event.getPlayer().getUniqueId());
    }
}
