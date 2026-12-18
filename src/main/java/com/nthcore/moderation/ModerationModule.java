package com.nthcore.moderation;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Fx;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.model.Sanction;
import com.nthcore.roles.RolesModule;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Module de moderation : sanctions persistantes, mutes et immobilisations. */
public final class ModerationModule implements Module, Listener {

    private static final List<String> COMMANDS = List.of(
            "ban", "tempban", "unban", "banip", "unbanip", "mute", "tempmute",
            "unmute", "kick", "freeze", "pop", "warn", "history", "staffchat", "annonce", "alt");

    private final NTHCore plugin;
    private final Object altLock = new Object();
    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
    private PopCheck popCheck;
    private ObservationCommand observation;
    private SandboxCommand sandbox;
    private BukkitTask cleanupTask;
    private BukkitTask freezeTask;

    public ModerationModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "moderation";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        popCheck = new PopCheck(plugin);
        Bukkit.getPluginManager().registerEvents(popCheck, plugin);
        ModerationCommand command = new ModerationCommand(plugin, this);
        for (String name : COMMANDS) {
            plugin.command(name, command);
        }
        cleanupTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                () -> plugin.sanctionsDao().expireOutdated(), 200L, 1200L);
        freezeTask = Bukkit.getScheduler().runTaskTimer(plugin, this::freezeEffects, 10L, 10L);
        plugin.command("avertissements", new AvertissementsCommand(plugin));
        observation = new ObservationCommand(plugin);
        plugin.command("observation", observation);
        Bukkit.getPluginManager().registerEvents(observation, plugin);
        sandbox = new SandboxCommand(plugin);
        plugin.command("sandbox", sandbox);
        Bukkit.getPluginManager().registerEvents(sandbox, plugin);
        Bukkit.getPluginManager().registerEvents(new AntispamGuard(plugin), plugin);
        plugin.command("antispam", new AntispamCommand(plugin));
    }

    /** Effets visuels autour des joueurs immobilises. */
    private void freezeEffects() {
        if (frozen.isEmpty()) {
            return;
        }
        for (UUID uuid : frozen) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                continue;
            }
            player.getWorld().spawnParticle(Particle.SNOWFLAKE, player.getLocation().add(0, 1.0, 0),
                    14, 0.45, 0.8, 0.45, 0.01);
            player.getWorld().spawnParticle(Particle.END_ROD, player.getLocation().add(0, 0.2, 0),
                    4, 0.3, 0.1, 0.3, 0.005);
            Fx.actionBar(player, "&b❄ Immobilisé par le staff");
        }
    }

    @Override
    public void disable() {
        if (cleanupTask != null) {
            cleanupTask.cancel();
        }
        if (freezeTask != null) {
            freezeTask.cancel();
        }
        if (popCheck != null) {
            popCheck.clear();
        }
        if (observation != null) {
            observation.restoreAll();
        }
        if (sandbox != null) {
            sandbox.restoreAll();
        }
        frozen.clear();
    }

    public PopCheck popCheck() {
        return popCheck;
    }

    @Override
    public String status() {
        return "actif, " + frozen.size() + " joueur(s) immobilise(s)";
    }

    public boolean isFrozen(UUID uuid) {
        return frozen.contains(uuid);
    }

    /** Bascule l'immobilisation et retourne le nouvel etat. */
    public boolean toggleFrozen(UUID uuid) {
        if (frozen.remove(uuid)) {
            return false;
        }
        frozen.add(uuid);
        return true;
    }

    // ------------------------------------------------------------- connexions

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        UUID uuid = event.getUniqueId();
        if (uuid == null) {
            return;
        }
        String ip = event.getAddress() == null ? null : event.getAddress().getHostAddress();
        String reason = null;

        Sanction ban = plugin.sanctionsDao().active(uuid, Sanction.SanctionType.BAN);
        if (ban != null) {
            reason = ban.reason();
            if (ban.expiresAt() != null) {
                reason = reason + " &8(&7" + Text.timeUntil(ban.expiresAt()) + "&8)";
            }
        } else if (ip != null) {
            Sanction ipBan = plugin.sanctionsDao().activeByIpValue(ip);
            if (ipBan != null) {
                reason = ipBan.reason();
            }
        }
        if (reason != null) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED,
                    Text.color("&cTu es banni de ce serveur.\n&7Raison : &f" + reason));
            return;
        }
        if (ip != null) {
            String altReason = altLimitReason(uuid, ip);
            if (altReason != null) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, altReason);
                return;
            }
            // Enregistre l'IP des la connexion autorisee : deux comptes qui
            // arrivent en meme temps ne peuvent pas depasser la limite.
            plugin.sanctionsDao().saveIp(uuid, ip);
        }
    }

    /** Raison de refus si la limite de comptes par IP est atteinte, sinon null. */
    private String altLimitReason(UUID uuid, String ip) {
        Conf conf = plugin.cfg().main();
        if (!conf.bool("alt-limit.enabled", true)) {
            return null;
        }
        int max = Math.max(1, conf.integer("alt-limit.max-accounts", 3));
        synchronized (altLock) {
            if (plugin.sanctionsDao().hasIp(uuid, ip)) {
                return null;
            }
            if (isAltExempt(uuid)) {
                return null;
            }
            int accounts = plugin.sanctionsDao().countAccountsOnIp(ip, uuid);
            if (accounts >= max) {
                plugin.getLogger().info("Limite de comptes par IP atteinte : " + uuid
                        + " refuse depuis " + ip + " (" + accounts + "/" + max + ").");
                return plugin.msg().text("moderation.alt-limit.kick", "max", max);
            }
        }
        return null;
    }

    /** Vrai si le joueur est exempte (role configure, permission ou operateur). */
    private boolean isAltExempt(UUID uuid) {
        try {
            if (Bukkit.getOfflinePlayer(uuid).isOp()) {
                return true;
            }
        } catch (RuntimeException ignored) {
            // Liste des operateurs indisponible : on continue avec les roles.
        }
        Set<String> wanted = new HashSet<>();
        for (String role : plugin.cfg().main().strings("alt-limit.bypass-roles",
                List.of("moderateur", "administrateur", "owner"))) {
            if (role != null && !role.isBlank()) {
                wanted.add(role.trim().toLowerCase(Locale.ROOT));
            }
        }
        RolesModule roles = plugin.modules() == null ? null
                : plugin.modules().get("roles", RolesModule.class);
        Set<String> effective = new HashSet<>();
        if (roles != null) {
            for (RolesModule.RoleDef def : roles.definitions().values()) {
                if (def.defaultRole()) {
                    effective.add(def.id());
                }
            }
        }
        List<String> assigned = plugin.db().query(
                "SELECT role FROM player_roles WHERE uuid = ? AND (expires = 0 OR expires > ?)",
                rs -> rs.getString(1), uuid.toString(), System.currentTimeMillis());
        for (String role : assigned) {
            if (role != null && !role.isBlank()) {
                effective.add(role.toLowerCase(Locale.ROOT));
            }
        }
        if (roles != null) {
            boolean changed = true;
            while (changed) {
                changed = false;
                for (String role : new ArrayList<>(effective)) {
                    RolesModule.RoleDef def = roles.definition(role);
                    if (def == null) {
                        continue;
                    }
                    for (String parent : def.inherit()) {
                        if (roles.definition(parent) != null && effective.add(parent)) {
                            changed = true;
                        }
                    }
                }
            }
            for (String role : effective) {
                if (wanted.contains(role)) {
                    return true;
                }
                RolesModule.RoleDef def = roles.definition(role);
                if (def != null && def.permissions().contains("nthcore.alt.bypass")) {
                    return true;
                }
            }
            return false;
        }
        for (String role : effective) {
            if (wanted.contains(role)) {
                return true;
            }
        }
        return false;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.getAddress() != null && player.getAddress().getAddress() != null) {
            plugin.sanctionsDao().saveIp(player.getUniqueId(),
                    player.getAddress().getAddress().getHostAddress());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        frozen.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ chat

    @EventHandler(priority = EventPriority.LOW)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        Sanction mute = plugin.sanctionsDao().active(player.getUniqueId(), Sanction.SanctionType.MUTE);
        if (mute == null) {
            return;
        }
        event.setCancelled(true);
        String reason = mute.reason() == null || mute.reason().isBlank() ? "Non precisee" : mute.reason();
        String extra = mute.expiresAt() == null ? "" : " &8(&7" + Text.timeUntil(mute.expiresAt()) + "&8)";
        String message = Text.color("&cTu es rendu muet. Raison : &f" + reason + extra);
        plugin.sync(() -> {
            if (player.isOnline()) {
                player.sendMessage(message);
                Fx.error(player);
            }
        });
    }

    // ---------------------------------------------------------------- freeze

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!frozen.contains(player.getUniqueId())) {
            return;
        }
        if (!event.hasChangedPosition()) {
            return;
        }
        org.bukkit.Location from = event.getFrom().clone();
        from.setYaw(event.getTo().getYaw());
        from.setPitch(event.getTo().getPitch());
        event.setTo(from);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && frozen.contains(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event instanceof EntityDamageByEntityEvent byEntity
                && byEntity.getDamager() instanceof Player damager
                && frozen.contains(damager.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @Override
    public void reload() {
        // Aucun cache de configuration a reconstruire.
    }
}
