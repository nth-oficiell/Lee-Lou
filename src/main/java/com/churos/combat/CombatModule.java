package com.churos.combat;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Module;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Tag de combat : impossible de deconnecter sans perdre son stuff. */
public final class CombatModule implements Module, Listener {

    private final ChurosSMP plugin;
    private final Map<UUID, Long> tagged = new ConcurrentHashMap<>();
    private BukkitTask timer;

    public CombatModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "combat";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        timer = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    @Override
    public void disable() {
        if (timer != null) {
            timer.cancel();
        }
        tagged.clear();
    }

    @Override
    public void reload() {
    }

    @Override
    public String status() {
        return tagged.size() + " joueur(s) en combat";
    }

    public long tagMillis() {
        return Math.max(3, plugin.cfg().main().integer("combat.tag-seconds", 15)) * 1000L;
    }

    public boolean inCombat(UUID uuid) {
        Long until = tagged.get(uuid);
        if (until == null) {
            return false;
        }
        if (until <= System.currentTimeMillis()) {
            tagged.remove(uuid);
            return false;
        }
        return true;
    }

    public long remaining(UUID uuid) {
        Long until = tagged.get(uuid);
        return until == null ? 0L : Math.max(0L, until - System.currentTimeMillis());
    }

    public void tag(Player player) {
        UUID uuid = player.getUniqueId();
        boolean already = inCombat(uuid);
        tagged.put(uuid, System.currentTimeMillis() + tagMillis());
        if (!already) {
            plugin.msg().send(player, "combat.tagged", "time", Text.duration(tagMillis()));
            Fx.actionBar(player, Text.color("&c⚔ Combat &8| &7Déconnexion interdite"));
        }
    }

    public void untag(UUID uuid, boolean notify) {
        if (tagged.remove(uuid) != null && notify) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.msg().send(player, "combat.ended");
                Fx.actionBar(player, Text.color("&aTu n'es plus en combat."));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim) || !(event.getDamager() instanceof Player attacker)
                || victim.equals(attacker)) {
            return;
        }
        tag(victim);
        tag(attacker);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        tagged.remove(event.getEntity().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (!inCombat(uuid)) {
            tagged.remove(uuid);
            return;
        }
        tagged.remove(uuid);
        Location location = player.getLocation().clone();
        if (location.getWorld() != null) {
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && !stack.getType().isAir()) {
                    location.getWorld().dropItemNaturally(location, stack);
                }
            }
            for (ItemStack stack : player.getInventory().getArmorContents()) {
                if (stack != null && !stack.getType().isAir()) {
                    location.getWorld().dropItemNaturally(location, stack);
                }
            }
            ItemStack offhand = player.getInventory().getItemInOffHand();
            if (offhand != null && !offhand.getType().isAir()) {
                location.getWorld().dropItemNaturally(location, offhand);
            }
        }
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setItemInOffHand(null);
        if (plugin.cfg().main().bool("combat.broadcast-logout", true)) {
            plugin.msg().broadcast("combat.logout", "player", player.getName());
        }
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (UUID uuid : Map.copyOf(tagged).keySet()) {
            Long until = tagged.get(uuid);
            if (until == null) {
                continue;
            }
            if (until <= now) {
                untag(uuid, true);
                continue;
            }
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                long seconds = (until - now + 999L) / 1000L;
                Fx.actionBar(player, Text.color("&c⚔ Combat &8| &7" + seconds + "s &8| &7Déconnexion interdite"));
            }
        }
    }
}
