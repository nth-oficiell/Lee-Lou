package com.churos.duel;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/** Module duel : defis consentis, arene configuree et restauration sans perte. */
public final class DuelModule implements Module, Listener {

    private final ChurosSMP plugin;
    private DuelService service;

    public DuelModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "duel";
    }

    @Override
    public void enable() {
        this.service = new DuelService(plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("duel", new DuelCommand(plugin, this));
        plugin.timer(() -> service.expire(), 20L, 20L);
    }

    @Override
    public void disable() {
        if (service != null) {
            service.shutdown();
        }
    }

    @Override
    public String status() {
        return service == null ? "inactif" : service.activeCount() + " duel(s)";
    }

    public void request(Player challenger, String target, long wager) {
        service.request(challenger, target, wager);
    }

    public void accept(Player target, String expectedName) {
        service.accept(target, expectedName);
    }

    public void deny(Player target, String expectedName) {
        service.deny(target, expectedName);
    }

    public void leave(Player player) {
        service.leave(player);
    }

    public void setArena(Player player, String point) {
        service.setArena(player, point);
    }

    public void info(CommandSender sender) {
        service.info(sender);
    }

    boolean inDuel(Player player) {
        return service.inDuel(player.getUniqueId());
    }

    // -------------------------------------------------------------- events

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        service.onDeath(event, event.getEntity());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        service.onRespawn(event, event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.onQuit(event.getPlayer());
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        service.onCommand(event);
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        service.onTeleport(event);
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        service.onDamage(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (inDuel(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlace(BlockPlaceEvent event) {
        if (inDuel(event.getPlayer())) {
            event.setCancelled(true);
        }
    }
}
