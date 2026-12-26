package com.churos.auth;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Module;
import com.churos.core.Text;
import com.churos.storage.AuthDao;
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

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Module d'authentification pour serveurs crack.
 *
 * Un compte crack ne prouve pas l'identite reelle du joueur : le mot de passe
 * protege uniquement l'acces au compte sur CE serveur. Les mots de passe ne
 * sont jamais stockes en clair ni journalises (BCrypt avec cout configurable).
 *
 * Les comptes premium ne passent ni par /register ni par /login : en
 * online-mode (ou UUID Mojang), la connexion est directe ; en offline-mode, le
 * pseudo est verifie aupres de l'API publique Mojang avant la connexion.
 * Trois points d'entree sont essayes dans l'ordre (api.minecraftservices.com
 * en premier, car l'ancien api.mojang.com/users renvoie parfois des 403) ; une
 * panne temporaire ne renvoie jamais un compte premium vers /register.
 */
public final class AuthModule implements Module, Listener {

    /** Points d'entree publics de Mojang, essayes dans l'ordre. */
    private static final String[] PREMIUM_ENDPOINTS = {
            "https://api.minecraftservices.com/minecraft/profile/lookup/name/",
            "https://api.mojang.com/minecraft/profile/lookup/name/",
            "https://api.mojang.com/users/profiles/minecraft/"
    };
    private static final long PREMIUM_RETRY_TICKS = 40L;
    private static final long PREMIUM_TRUE_TTL_MS = 6 * 3_600_000L;
    private static final long PREMIUM_FALSE_TTL_MS = 5 * 60_000L;
    private static final Pattern PROFILE_ID = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F]{32})\"");
    private static final Pattern PROFILE_NAME = Pattern.compile("\"name\"\\s*:\\s*\"([A-Za-z0-9_]{1,16})\"");

    private final ChurosSMP plugin;
    private final Set<UUID> authenticated = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> deadlines = new ConcurrentHashMap<>();
    private final Set<UUID> checking = ConcurrentHashMap.newKeySet();
    private final Set<UUID> premiumPending = ConcurrentHashMap.newKeySet();
    private final Map<String, PremiumCache> premiumCache = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private BukkitTask reminderTask;
    private BukkitTask sessionTask;

    private record PremiumCache(boolean premium, long expiresAt) {
    }

    private enum Lookup {
        PREMIUM, NOT_PREMIUM, UNKNOWN
    }

    public AuthModule(ChurosSMP plugin) {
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
        premiumPending.clear();
        premiumCache.clear();
    }

    @Override
    public String status() {
        return "actif, " + authenticated.size() + " joueur(s) connecte(s)"
                + (premiumPending.isEmpty() ? "" : ", " + premiumPending.size() + " verification(s) premium");
    }

    public boolean isAuthenticated(UUID uuid) {
        return authenticated.contains(uuid);
    }

    /** Erreur de session : nettoie l'etat d'un joueur. */
    public void unauthenticate(UUID uuid) {
        authenticated.remove(uuid);
        deadlines.remove(uuid);
        checking.remove(uuid);
        premiumPending.remove(uuid);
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

    /** Les comptes premium ne s'enregistrent pas et ne se connectent pas par mot de passe. */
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
        boolean checkPremium = premiumAutoLogin() && !Bukkit.getOnlineMode() && uuid.version() != 4;
        lock(player, record, checkPremium);
        if (checkPremium) {
            checkMojangPremium(player, record);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        authenticated.remove(uuid);
        deadlines.remove(uuid);
        checking.remove(uuid);
        premiumPending.remove(uuid);
        plugin.input().cancel(event.getPlayer());
    }

    private void lock(Player player, AuthDao.AuthRecord record) {
        lock(player, record, false);
    }

    private void lock(Player player, AuthDao.AuthRecord record, boolean premiumCheck) {
        UUID uuid = player.getUniqueId();
        authenticated.remove(uuid);
        deadlines.put(uuid, System.currentTimeMillis() + loginTimeoutMillis());
        if (blindLocked()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 60 * 30, 0, false, false, false));
        }
        if (premiumCheck) {
            premiumPending.add(uuid);
            Fx.actionBar(player, plugin.msg().raw("auth.premium-checking"));
            return;
        }
        premiumPending.remove(uuid);
        String subtitle = record == null
                ? "&f/register <motdepasse> <confirmation>"
                : "&f/login <motdepasse>";
        Fx.title(player, "&b&lCHUROS SMP", subtitle, 5, 100, 10);
        plugin.msg().sendRaw(player, plugin.msg().prefix() + (record == null
                ? "&eBienvenue ! Crée ton compte avec &f/register <motdepasse> <confirmation>&e."
                : "&eConnecte-toi avec &f/login <motdepasse>&e."));
        if (record == null) {
            plugin.msg().sendRaw(player, "&8Un compte crack ne garantit pas l'identité réelle : "
                    + "choisis un mot de passe unique.");
        }
    }

    /**
     * Verifie en asynchrone si le pseudo appartient a un compte premium Mojang.
     * Si oui, le joueur est connecte automatiquement ; si non, la connexion
     * crack classique (/register ou /login) reprend. Si Mojang ne donne pas de
     * reponse exploitable (403, 429, delai...), la verification est relancee :
     * un compte premium n'est jamais envoye vers /register a cause d'une panne.
     */
    private void checkMojangPremium(Player player, AuthDao.AuthRecord record) {
        UUID uuid = player.getUniqueId();
        String name = player.getName();
        premiumPending.add(uuid);
        plugin.async(() -> {
            Boolean premium = lookupPremium(name);
            plugin.sync(() -> {
                if (!premiumPending.contains(uuid) || authenticated.contains(uuid)) {
                    return;
                }
                Player online = Bukkit.getPlayer(uuid);
                if (online == null || !online.isOnline()) {
                    premiumPending.remove(uuid);
                    deadlines.remove(uuid);
                    return;
                }
                if (premium != null) {
                    premiumPending.remove(uuid);
                    if (premium) {
                        authenticate(online, "auth.premium");
                    } else {
                        lock(online, record);
                    }
                    return;
                }
                Long deadline = deadlines.get(uuid);
                if (deadline != null && System.currentTimeMillis() >= deadline) {
                    return;
                }
                Fx.actionBar(online, plugin.msg().raw("auth.premium-checking"));
                plugin.later(() -> {
                    if (premiumPending.contains(uuid) && !authenticated.contains(uuid) && online.isOnline()) {
                        checkMojangPremium(online, record);
                    }
                }, PREMIUM_RETRY_TICKS);
            });
        });
    }

    /**
     * Interroge les points d'entree Mojang : true (premium), false (pseudo
     * inconnu de Mojang), ou null si aucun point d'entree n'a repondu
     * clairement. Seules les reponses claires sont mises en cache.
     */
    private Boolean lookupPremium(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        PremiumCache cached = premiumCache.get(key);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.premium();
        }
        for (int round = 0; round < 2; round++) {
            for (String endpoint : PREMIUM_ENDPOINTS) {
                Lookup lookup = queryPremium(endpoint + URLEncoder.encode(name, StandardCharsets.UTF_8), name);
                if (lookup == Lookup.PREMIUM) {
                    premiumCache.put(key, new PremiumCache(true, System.currentTimeMillis() + PREMIUM_TRUE_TTL_MS));
                    return true;
                }
                if (lookup == Lookup.NOT_PREMIUM) {
                    premiumCache.put(key, new PremiumCache(false, System.currentTimeMillis() + PREMIUM_FALSE_TTL_MS));
                    return false;
                }
            }
            if (round == 0) {
                try {
                    Thread.sleep(400L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }
        premiumCache.remove(key);
        return null;
    }

    /** Un seul appel HTTP : 200 = premium, 204/404 = inconnu, le reste = incertain. */
    private Lookup queryPremium(String url, String name) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(4))
                    .header("Accept", "application/json")
                    .header("User-Agent", "ChurosSMP/1.0")
                    .GET()
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 200) {
                Matcher id = PROFILE_ID.matcher(response.body());
                Matcher profileName = PROFILE_NAME.matcher(response.body());
                if (id.find() && profileName.find() && profileName.group(1).equalsIgnoreCase(name)) {
                    return Lookup.PREMIUM;
                }
                plugin.getLogger().warning("Verification premium Mojang : reponse incomplete pour "
                        + name + " (" + url + ").");
                return Lookup.UNKNOWN;
            }
            if (status == 204 || status == 404) {
                return Lookup.NOT_PREMIUM;
            }
            plugin.getLogger().warning("Verification premium Mojang : HTTP " + status
                    + " pour " + name + " (" + url + "), nouvel essai.");
            return Lookup.UNKNOWN;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Lookup.UNKNOWN;
        } catch (Exception e) {
            plugin.getLogger().warning("Verification premium Mojang impossible pour " + name
                    + " (" + url + ") : " + e.getMessage());
            return Lookup.UNKNOWN;
        }
    }

    /** Marque le joueur comme authentifie et retire les restrictions. */
    public void authenticate(Player player, String messageKey) {
        UUID uuid = player.getUniqueId();
        authenticated.add(uuid);
        deadlines.remove(uuid);
        checking.remove(uuid);
        premiumPending.remove(uuid);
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
                premiumPending.remove(uuid);
                continue;
            }
            Long deadline = deadlines.get(uuid);
            if (deadline == null) {
                continue;
            }
            if (now >= deadline) {
                deadlines.remove(uuid);
                premiumPending.remove(uuid);
                player.kickPlayer(Text.color(plugin.msg().raw("auth.timeout")));
                continue;
            }
            if (premiumPending.contains(uuid)) {
                Fx.actionBar(player, plugin.msg().raw("auth.premium-checking"));
                continue;
            }
            long seconds = Math.max(1L, (deadline - now) / 1000L);
            Fx.actionBar(player, "&e/login &7ou &e/register &8| &7Temps : &f" + seconds + "s");
        }
    }
}
