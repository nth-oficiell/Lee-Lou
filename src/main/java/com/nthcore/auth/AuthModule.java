package com.nthcore.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.storage.AuthDao;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module d'authentification pour serveurs crack.
 *
 * Un compte crack ne prouve pas l'identite reelle du joueur : le mot de passe
 * protege uniquement l'acces au compte sur CE serveur. Les mots de passe ne
 * sont jamais stockes en clair ni journalises (BCrypt avec cout configurable).
 */
public final class AuthModule implements Module, Listener {

    private final NTHCore plugin;
    private final Set<UUID> authenticated = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> deadlines = new ConcurrentHashMap<>();
    private final Set<UUID> checking = ConcurrentHashMap.newKeySet();
    private BukkitTask reminderTask;
    private BukkitTask sessionTask;

    public AuthModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "auth";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getPluginManager().registerEvents(new AuthListener(plugin, this), plugin);
        AuthCommand command = new AuthCommand(plugin, this);
        plugin.command("register", command);
        plugin.command("login", command);
        plugin.command("changepassword", command);

        reminderTask = Bukkit.getScheduler().runTaskTimer(plugin, this::remind, 20L, 40L);
        sessionTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                () -> plugin.authDao().clearExpiredSessions(), 600L, 6000L);
    }

    @Override
    public void disable() {
        if (reminderTask != null) {
            reminderTask.cancel();
        }
        if (sessionTask != null) {
            sessionTask.cancel();
        }
        authenticated.clear();
        deadlines.clear();
        checking.clear();
    }

    @Override
    public String status() {
        return "actif, " + authenticated.size() + " joueur(s) connecte(s)";
    }

    public boolean isAuthenticated(UUID uuid) {
        return authenticated.contains(uuid);
    }

    /** Erreur de session : nettoie l'etat d'un joueur. */
    public void unauthenticate(UUID uuid) {
        authenticated.remove(uuid);
        deadlines.remove(uuid);
        checking.remove(uuid);
    }

    /** Empeche deux verifications BCrypt simultanees pour un meme joueur. */
    public boolean beginCheck(UUID uuid) {
        return checking.add(uuid);
    }

    public void endCheck(UUID uuid) {
        checking.remove(uuid);
    }

    public String hash(String password) {
        return BCrypt.withDefaults().hashToString(bcryptCost(), password.toCharArray());
    }

    public boolean verify(String password, String hash) {
        if (password == null || hash == null) {
            return false;
        }
        try {
            char[] chars = password.toCharArray();
            try {
                return BCrypt.verifyer().verify(chars, hash).verified;
            } finally {
                java.util.Arrays.fill(chars, '\0');
            }
        } catch (RuntimeException e) {
            return false;
        }
    }

    public int bcryptCost() {
        return Math.max(4, Math.min(31, plugin.cfg().main().integer("auth.bcrypt-cost", 12)));
    }

    public int minPasswordLength() {
        return Math.max(4, plugin.cfg().main().integer("auth.min-password-length", 6));
    }

    public int maxAttempts() {
        return Math.max(1, plugin.cfg().main().integer("auth.max-attempts", 5));
    }

    public long lockMillis() {
        return Math.max(1, plugin.cfg().main().integer("auth.lock-minutes", 5)) * 60_000L;
    }

    public long sessionMillis() {
        return Math.max(1, plugin.cfg().main().integer("auth.session-hours", 6)) * 3_600_000L;
    }

    public long loginTimeoutMillis() {
        return Math.max(15, plugin.cfg().main().integer("auth.login-timeout-seconds", 120)) * 1_000L;
    }

    private boolean blindLocked() {
        return plugin.cfg().main().bool("auth.blind-locked-players", true);
    }

    /** Les comptes premium (serveur online-mode ou UUID Mojang) ne s'enregistrent pas. */
    public boolean premiumAutoLogin() {
        return plugin.cfg().main().bool("auth.premium-auto-login", true);
    }

    // ---------------------------------------------------------------- lifecycle

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (premiumAutoLogin() && (Bukkit.getOnlineMode() || uuid.version() == 4)) {
            authenticate(player, "auth.premium");
            return;
        }
        AuthDao.AuthRecord record = plugin.authDao().get(uuid);
        if (record != null) {
            Long session = plugin.authDao().session(uuid);
            if (session != null && session > System.currentTimeMillis()) {
                authenticate(player, "auth.session.restored");
                return;
            }
        }
        lock(player, record);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        authenticated.remove(uuid);
        deadlines.remove(uuid);
        checking.remove(uuid);
        plugin.input().cancel(event.getPlayer());
    }

    private void lock(Player player, AuthDao.AuthRecord record) {
        UUID uuid = player.getUniqueId();
        authenticated.remove(uuid);
        deadlines.put(uuid, System.currentTimeMillis() + loginTimeoutMillis());
        if (blindLocked()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 60 * 30, 0, false, false, false));
        }
        String subtitle = record == null
                ? "&f/register <motdepasse> <confirmation>"
                : "&f/login <motdepasse>";
        Fx.title(player, "&b&lNTHCore", subtitle, 5, 100, 10);
        plugin.msg().sendRaw(player, plugin.msg().prefix() + (record == null
                ? "&eBienvenue ! Crée ton compte avec &f/register <motdepasse> <confirmation>&e."
                : "&eConnecte-toi avec &f/login <motdepasse>&e."));
        if (record == null) {
            plugin.msg().sendRaw(player, "&8Un compte crack ne garantit pas l'identité réelle : "
                    + "choisis un mot de passe unique.");
        }
    }

    /** Marque le joueur comme authentifie et retire les restrictions. */
    public void authenticate(Player player, String messageKey) {
        UUID uuid = player.getUniqueId();
        authenticated.add(uuid);
        deadlines.remove(uuid);
        checking.remove(uuid);
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        if (messageKey != null) {
            plugin.msg().send(player, messageKey);
        }
        Fx.title(player, "&a&lBienvenue", "&7Bon jeu sur le serveur", 5, 40, 10);
        Fx.success(player);
    }

    private void remind() {
        long now = System.currentTimeMillis();
        for (UUID uuid : java.util.List.copyOf(deadlines.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                deadlines.remove(uuid);
                continue;
            }
            Long deadline = deadlines.get(uuid);
            if (deadline == null) {
                continue;
            }
            if (now >= deadline) {
                deadlines.remove(uuid);
                player.kickPlayer(Text.color(plugin.msg().raw("auth.timeout")));
                continue;
            }
            long seconds = Math.max(1L, (deadline - now) / 1000L);
            Fx.actionBar(player, "&e/login &7ou &e/register &8| &7Temps : &f" + seconds + "s");
        }
    }
}
