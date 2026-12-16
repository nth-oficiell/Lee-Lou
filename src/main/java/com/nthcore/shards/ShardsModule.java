package com.nthcore.shards;

import com.nthcore.NTHCore;
import com.nthcore.boost.BoostModule;
import com.nthcore.core.Fx;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.model.Account;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shards : monnaie gagnee en jouant (1 shard par 10 minutes) et en eliminant
 * des joueurs (10 shards par elimination). A depenser dans la boutique
 * /shards ou chez le marchand villager du BedWars.
 */
public final class ShardsModule implements Module, Listener {

    private final NTHCore plugin;
    private final Map<UUID, Integer> seconds = new ConcurrentHashMap<>();
    private BukkitTask timer;

    public ShardsModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "shards";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("shards", new ShardsCommand(plugin, this));
        timer = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    @Override
    public void disable() {
        if (timer != null) {
            timer.cancel();
        }
        seconds.clear();
    }

    @Override
    public void reload() {
    }

    @Override
    public String status() {
        return "actif";
    }

    public int minutesPerShard() {
        return Math.max(1, plugin.cfg().get("shards").integer("minutes-per-shard", 10));
    }

    public int killReward() {
        return Math.max(0, plugin.cfg().get("shards").integer("kill-reward", 10));
    }

    public static String display(long amount) {
        return Text.color("&b" + Text.number(Math.max(0, amount)) + " shard" + (amount > 1 ? "s" : ""));
    }

    public long balance(UUID uuid) {
        return plugin.accounts().get(uuid).shards;
    }

    /** Ajoute des shards (bonus /boosty applique). */
    public long add(UUID uuid, long amount) {
        if (amount <= 0) {
            return 0;
        }
        BoostModule boost = plugin.modules().get("boost", BoostModule.class);
        long gain = boost == null ? amount : boost.applyShards(uuid, amount);
        Account account = plugin.accounts().get(uuid);
        account.shards += gain;
        plugin.accounts().markDirty(account);
        return gain;
    }

    public boolean remove(UUID uuid, long amount) {
        if (amount <= 0) {
            return false;
        }
        Account account = plugin.accounts().get(uuid);
        if (account.shards < amount) {
            return false;
        }
        account.shards -= amount;
        plugin.accounts().markDirty(account);
        return true;
    }

    public void set(UUID uuid, long amount) {
        Account account = plugin.accounts().get(uuid);
        account.shards = Math.max(0, amount);
        plugin.accounts().markDirty(account);
    }

    private void tick() {
        int needed = minutesPerShard() * 60;
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            int elapsed = seconds.merge(uuid, 1, Integer::sum);
            if (elapsed >= needed) {
                seconds.put(uuid, elapsed - needed);
                long gain = add(uuid, 1);
                if (gain > 0) {
                    plugin.msg().send(player, "shards.earned-playtime", "amount", gain);
                    Fx.actionBar(player, Text.color("&b+" + gain + " shard" + (gain > 1 ? "s" : "")
                            + " &8| &7Total : &f" + balance(uuid)));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return;
        }
        int reward = killReward();
        if (reward <= 0) {
            return;
        }
        long gain = add(killer.getUniqueId(), reward);
        if (gain > 0) {
            plugin.msg().send(killer, "shards.kill-reward",
                    "player", victim.getName(), "amount", gain);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        seconds.putIfAbsent(event.getPlayer().getUniqueId(), 0);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        seconds.remove(event.getPlayer().getUniqueId());
    }

    public void openShop(Player player) {
        new ShardShopGui(plugin, this, player).open();
    }
}
