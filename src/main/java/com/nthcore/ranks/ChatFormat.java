package com.nthcore.ranks;

import com.nthcore.core.Text;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

/** Format de chat commun : prefixe eventuel, pseudo, separateur, message. */
public final class ChatFormat implements Listener {

    private final Prefixes prefixes;

    public ChatFormat(Prefixes prefixes) {
        this.prefixes = prefixes;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        String raw = prefixes.raw(event.getPlayer().getUniqueId());
        // Un prefixe contenant % casserait String.format : on l'echappe.
        String prefix = raw.isEmpty() ? "&7" : raw.replace("%", "%%") + " &r";
        event.setFormat(Text.color(prefix + "%1$s &8» &f%2$s"));
    }
}
