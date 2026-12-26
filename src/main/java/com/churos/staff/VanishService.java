package com.churos.staff;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Mode vanish du staff : le joueur disparait des autres joueurs (sauf ceux qui
 * possedent la permission de voir les joueurs vanishes) et les mobs l'ignorent.
 * L'etat reste en memoire et est retire a la deconnexion.
 */
public final class VanishService implements Listener {

    private static final String SEE_PERMISSION = "churos.vanish.see";

    private final ChurosSMP plugin;
    private final Set<UUID> vanished = new HashSet<>();

    public VanishService(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public boolean isVanished(UUID uuid) {
        return vanished.contains(uuid);
    }

    /**
     * Nombre de joueurs visibles par ce spectateur : les joueurs en vanish
     * qu'il n'a pas le droit de voir ne sont pas comptes.
     */
    public int visibleOnlineCount(Player viewer) {
        boolean see = viewer != null && viewer.hasPermission(SEE_PERMISSION);
        int count = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!see && viewer != null && !online.equals(viewer) && vanished.contains(online.getUniqueId())) {
                continue;
            }
            count++;
        }
        return count;
    }

    /** Bascule le vanish et retourne le nouvel etat. */
    public boolean toggle(Player player) {
        if (vanished.remove(player.getUniqueId())) {
            show(player);
            fakeBroadcast(player, "vanish.fake-join");
            plugin.msg().send(player, "vanish.disabled");
            Fx.actionBar(player, plugin.msg().text("vanish.actionbar-off"));
            return false;
        }
        vanished.add(player.getUniqueId());
        hide(player);
        fakeBroadcast(player, "vanish.fake-quit");
        plugin.msg().send(player, "vanish.enabled");
        Fx.actionBar(player, plugin.msg().text("vanish.actionbar-on"));
        return true;
    }

    /** Faux message de connexion/deconnexion visible par tous les autres joueurs. */
    private void fakeBroadcast(Player player, String key) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player)) {
                plugin.msg().send(other, key, "player", player.getName());
            }
        }
    }

    public void shutdown() {
        for (UUID uuid : vanished) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                show(player);
            }
        }
        vanished.clear();
    }

    private void hide(Player player) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(player) && !other.hasPermission(SEE_PERMISSION)) {
                other.hidePlayer(plugin, player);
            }
        }
    }

    private void show(Player player) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            other.showPlayer(plugin, player);
        }
    }

    // ------------------------------------------------------------- evenements

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player joining = event.getPlayer();
        if (!joining.hasPermission(SEE_PERMISSION)) {
            for (UUID uuid : vanished) {
                Player invisible = Bukkit.getPlayer(uuid);
                if (invisible != null && !invisible.equals(joining)) {
                    joining.hidePlayer(plugin, invisible);
                }
            }
        }
        if (vanished.contains(joining.getUniqueId())) {
            hide(joining);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (vanished.remove(event.getPlayer().getUniqueId())) {
            event.setQuitMessage(null);
        }
    }

    @EventHandler
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player target && vanished.contains(target.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !vanished.contains(victim.getUniqueId())) {
            return;
        }
        if (event.getDamager() instanceof Player damager && damager.hasPermission(SEE_PERMISSION)) {
            return;
        }
        event.setCancelled(true);
    }
}
