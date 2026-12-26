package com.churos.homes;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Demandes /tpa avec expiration, limite et cooldown. */
public final class TpaService {

    private final ChurosSMP plugin;
    private final Teleports teleports;
    private final Map<UUID, List<Request>> requests = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private record Request(UUID from, UUID to, long expiresAt, boolean here) {
    }

    public TpaService(ChurosSMP plugin, Teleports teleports) {
        this.plugin = plugin;
        this.teleports = teleports;
    }

    public boolean send(Player from, Player to) {
        return request(from, to, false);
    }

    /** Demande au joueur cible de venir a la position de l'emetteur. */
    public boolean sendHere(Player from, Player to) {
        return request(from, to, true);
    }

    private boolean request(Player from, Player to, boolean here) {
        if (from.getUniqueId().equals(to.getUniqueId())) {
            plugin.msg().send(from, "homes.tpa.self");
            return false;
        }
        long now = System.currentTimeMillis();
        long cooldownMs = Math.max(0, plugin.cfg().homes().integer("tpa.cooldown", 10)) * 1000L;
        long until = cooldowns.getOrDefault(from.getUniqueId(), 0L);
        if (now < until) {
            plugin.msg().send(from, "general.cooldown", "time", (until - now) / 1000L + "s");
            return false;
        }
        expire();
        List<Request> pending = requests.computeIfAbsent(to.getUniqueId(), key -> new ArrayList<>());
        int max = Math.max(1, plugin.cfg().homes().integer("tpa.max-pending", 5));
        if (pending.size() >= max) {
            plugin.msg().send(from, "homes.tpa.pending-limit");
            return false;
        }
        pending.removeIf(request -> request.from().equals(from.getUniqueId()));
        long timeout = Math.max(1, plugin.cfg().homes().integer("tpa.timeout", 60)) * 1000L;
        pending.add(new Request(from.getUniqueId(), to.getUniqueId(), now + timeout, here));
        cooldowns.put(from.getUniqueId(), now + cooldownMs);
        if (here) {
            plugin.msg().send(from, "homes.tpahere.sent", "player", to.getName());
            plugin.msg().send(to, "homes.tpahere.received", "player", from.getName());
        } else {
            plugin.msg().send(from, "homes.tpa.sent", "player", to.getName());
            plugin.msg().send(to, "homes.tpa.received", "player", from.getName());
        }
        if (plugin.prefs().enabled(to.getUniqueId(), "tpauto", false)) {
            plugin.msg().send(to, "homes.tpauto.auto", "player", from.getName());
            return accept(to, from.getName());
        }
        Fx.click(to);
        return true;
    }

    public boolean accept(Player target, String fromName) {
        Request request = find(target, fromName);
        if (request == null) {
            plugin.msg().send(target, "homes.tpa.none");
            Fx.error(target);
            return false;
        }
        Player requester = Bukkit.getPlayer(request.from());
        if (requester == null) {
            plugin.msg().send(target, "general.target-offline");
            return false;
        }
        if (request.here()) {
            plugin.msg().send(target, "homes.tpahere.accepted");
            plugin.msg().send(requester, "homes.tpahere.accept-target", "player", target.getName());
            Fx.success(target);
            Fx.play(target, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9F, 1.4F);
            Fx.play(requester, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9F, 1.4F);
            teleports.teleportNow(target, requester.getLocation(), "homes.teleported", "name", requester.getName());
            return true;
        }
        plugin.msg().send(target, "homes.tpa.accepted");
        plugin.msg().send(requester, "homes.tpa.sent-accept", "player", target.getName());
        Fx.success(target);
        Fx.play(target, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9F, 1.4F);
        Fx.play(requester, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9F, 1.4F);
        teleports.teleportNow(requester, target.getLocation(), "homes.teleported", "name", target.getName());
        return true;
    }

    public boolean deny(Player target, String fromName) {
        Request request = find(target, fromName);
        if (request == null) {
            plugin.msg().send(target, "homes.tpa.none");
            Fx.error(target);
            return false;
        }
        plugin.msg().send(target, "homes.tpa.denied");
        Fx.play(target, Sound.BLOCK_NOTE_BLOCK_BASS, 0.9F, 0.8F);
        Player requester = Bukkit.getPlayer(request.from());
        if (requester != null) {
            plugin.msg().send(requester, "homes.tpa.denied-target", "player", target.getName());
            Fx.play(requester, Sound.BLOCK_NOTE_BLOCK_BASS, 0.9F, 0.8F);
        }
        return true;
    }

    private Request find(Player target, String fromName) {
        expire();
        List<Request> pending = requests.get(target.getUniqueId());
        if (pending == null || pending.isEmpty()) {
            return null;
        }
        Request found = null;
        for (Request request : pending) {
            Player requester = Bukkit.getPlayer(request.from());
            if (requester == null) {
                continue;
            }
            if (fromName == null || requester.getName().equalsIgnoreCase(fromName)) {
                found = request;
            }
        }
        final Request selected = found;
        if (selected != null) {
            pending.removeIf(request -> request.from().equals(selected.from()));
        }
        return found;
    }

    public List<String> pendingNames(Player target) {
        expire();
        List<Request> pending = requests.get(target.getUniqueId());
        if (pending == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (Request request : pending) {
            Player requester = Bukkit.getPlayer(request.from());
            if (requester != null) {
                names.add(requester.getName());
            }
        }
        return names;
    }

    /** Retire les demandes expirees ou dont l'emetteur est hors ligne. */
    public void expire() {
        long now = System.currentTimeMillis();
        for (List<Request> pending : requests.values()) {
            pending.removeIf(request -> request.expiresAt() <= now || Bukkit.getPlayer(request.from()) == null);
        }
        requests.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    public void clear(UUID uuid) {
        requests.remove(uuid);
        cooldowns.remove(uuid);
        for (List<Request> pending : requests.values()) {
            pending.removeIf(request -> request.from().equals(uuid));
        }
    }

    public void shutdown() {
        requests.clear();
        cooldowns.clear();
    }
}
