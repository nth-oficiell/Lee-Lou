package com.churos.homes;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * File d'attente de /rtp : une seule teleportation aleatoire est traitee a la
 * fois, a intervalle regulier, pour eviter de generer plusieurs chunks d'un
 * coup et de faire ramer le serveur.
 */
public final class RtpQueueService implements Listener {

    private final ChurosSMP plugin;
    private final HomesModule homes;
    private final Deque<UUID> queue = new ArrayDeque<>();
    private final Set<UUID> members = new HashSet<>();
    private BukkitTask task;

    public RtpQueueService(ChurosSMP plugin, HomesModule homes) {
        this.plugin = plugin;
        this.homes = homes;
    }

    public void start() {
        int interval = Math.max(5, plugin.cfg().homes().integer("rtp-queue.interval-ticks", 40));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::process, interval, interval);
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        queue.clear();
        members.clear();
    }

    public boolean enabled() {
        return plugin.cfg().homes().bool("rtp-queue.enabled", true);
    }

    public int size() {
        return queue.size();
    }

    public int maxSize() {
        return Math.max(1, plugin.cfg().homes().integer("rtp-queue.max-size", 30));
    }

    public boolean contains(UUID uuid) {
        return members.contains(uuid);
    }

    /** Position 1-based dans la file, 0 si absent. */
    public int position(UUID uuid) {
        int index = 1;
        for (UUID queued : queue) {
            if (queued.equals(uuid)) {
                return index;
            }
            index++;
        }
        return 0;
    }

    public boolean join(Player player) {
        if (!enabled()) {
            plugin.msg().send(player, "rtpqueue.disabled");
            return false;
        }
        if (members.contains(player.getUniqueId())) {
            plugin.msg().send(player, "rtpqueue.already", "position", position(player.getUniqueId()));
            return false;
        }
        if (queue.size() >= maxSize()) {
            plugin.msg().send(player, "rtpqueue.full", "max", maxSize());
            return false;
        }
        queue.addLast(player.getUniqueId());
        members.add(player.getUniqueId());
        plugin.msg().send(player, "rtpqueue.joined",
                "position", queue.size(), "total", queue.size());
        return true;
    }

    public boolean leave(Player player) {
        if (!members.remove(player.getUniqueId())) {
            plugin.msg().send(player, "rtpqueue.not-in");
            return false;
        }
        queue.removeIf(uuid -> uuid.equals(player.getUniqueId()));
        plugin.msg().send(player, "rtpqueue.left");
        return true;
    }

    public void status(Player player) {
        int position = position(player.getUniqueId());
        if (position == 0) {
            plugin.msg().send(player, "rtpqueue.not-in");
            return;
        }
        plugin.msg().send(player, "rtpqueue.position",
                "position", position, "total", queue.size());
    }

    private void process() {
        if (!enabled() || queue.isEmpty()) {
            return;
        }
        queue.removeIf(uuid -> {
            if (Bukkit.getPlayer(uuid) == null) {
                members.remove(uuid);
                return true;
            }
            return false;
        });
        UUID next = queue.pollFirst();
        if (next == null) {
            return;
        }
        members.remove(next);
        Player player = Bukkit.getPlayer(next);
        if (player == null) {
            return;
        }
        plugin.msg().send(player, "rtpqueue.turn");
        try {
            homes.teleports().rtp(player, null);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.WARNING,
                    "Echec de la teleportation aleatoire pour " + player.getName(), e);
            plugin.msg().sendRaw(player, plugin.msg().prefix()
                    + "&cLa teleportation aleatoire a echoue, reessaie plus tard.");
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        members.remove(uuid);
        queue.removeIf(queued -> queued.equals(uuid));
    }
}
