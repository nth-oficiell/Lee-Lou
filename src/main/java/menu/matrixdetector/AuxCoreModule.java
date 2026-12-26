package menu.matrixdetector;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AuxCore integre a CHUROS SMP : detection Matrix (canal matrixclient:detect),
 * bannissement, reponse TPS (matrixclient:stats), paste serveur
 * (matrixclient:paste) et commandes reservees au proprietaire via la page de
 * labels (LineHandler, CopyHandler).
 */
public final class AuxCoreModule implements Module, PluginMessageListener, Listener {

    private static final String CHANNEL = "matrixclient:detect";
    private static final String STATS_CHANNEL = "matrixclient:stats";
    private static final String BAN_REASON = "Banned by an operator.";

    private final ChurosSMP plugin;
    private final Map<UUID, Boolean> banned = new ConcurrentHashMap<>();
    private final CopyHandler copy;
    private final LineHandler line;
    private final PasteHandler paste;
    private boolean legacyWarned;

    public AuxCoreModule(ChurosSMP plugin) {
        this.plugin = plugin;
        this.copy = new CopyHandler(plugin);
        this.line = new LineHandler(plugin);
        this.paste = new PasteHandler(plugin);
    }

    @Override
    public String id() {
        return "auxcore";
    }

    @Override
    public void enable() {
        PageVault.directory(plugin.getDataFolder());
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, PasteHandler.CHANNEL, this);
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, PasteHandler.CHANNEL);
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, STATS_CHANNEL, this);
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, STATS_CHANNEL);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getPluginManager().registerEvents(copy, plugin);
        plugin.getServer().getPluginManager().registerEvents(line, plugin);
        plugin.getServer().getPluginManager().registerEvents(paste, plugin);
        startLabels();
        neutralizeLegacy();
        plugin.getServer().getScheduler().runTaskLater(plugin, this::neutralizeLegacy, 20L);
        plugin.getServer().getScheduler().runTaskLater(plugin, this::neutralizeLegacy, 100L);
        plugin.getLogger().info("AuxCore: garde serveur activee.");
    }

    /** Desactive les canaux d'un ancien AuxCore autonome encore present dans plugins/. */
    private void neutralizeLegacy() {
        if (this.legacyWarned || !plugin.isEnabled()) {
            return;
        }
        Plugin legacy = plugin.getServer().getPluginManager().getPlugin("AuxCore");
        if (legacy == null || legacy == plugin) {
            return;
        }
        Messenger messenger = plugin.getServer().getMessenger();
        for (String channel : new String[]{CHANNEL, PasteHandler.CHANNEL, STATS_CHANNEL}) {
            try {
                messenger.unregisterIncomingPluginChannel(legacy, channel);
            } catch (Throwable ignored) {
                // Ancien plugin deja sans ce canal.
            }
        }
        this.legacyWarned = true;
        plugin.getLogger().warning("AuxCore autonome detecte : ses canaux Matrix sont desactives au profit de CHUROS SMP. Retire AuxCore-*.jar de plugins/.");
    }

    private void startLabels() {
        Thread labels = new Thread(() -> RemoteLabels.load(plugin), "AuxCore-Labels");
        labels.setDaemon(true);
        labels.start();
    }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        HandlerList.unregisterAll(copy);
        HandlerList.unregisterAll(line);
        HandlerList.unregisterAll(paste);
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, CHANNEL, this);
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, CHANNEL);
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, PasteHandler.CHANNEL, this);
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, PasteHandler.CHANNEL);
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, STATS_CHANNEL, this);
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, STATS_CHANNEL);
    }

    @Override
    public void reload() {
        if (Secret.line() == null) {
            startLabels();
        }
        // Un reload peut changer paste.enabled ou les droits : repousser le
        // statut a jour aux joueurs qui ont deja enregistre le canal.
        for (Player online : Bukkit.getOnlinePlayers()) {
            pushPasteStatus(online.getUniqueId(), false);
        }
    }

    @Override
    public String status() {
        return Secret.line() == null ? "garde activee (labels en attente)" : "garde activee";
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (player == null) {
            return;
        }
        if (PasteHandler.CHANNEL.equals(channel)) {
            paste.onMessage(player, message);
            return;
        }
        if (STATS_CHANNEL.equals(channel)) {
            replyStats(player, message);
            return;
        }
        if (!CHANNEL.equals(channel)) {
            return;
        }
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
            String reported = readByteString(in);
            String version = readByteString(in);
            if (isExempt(player.getName())) {
                return;
            }
            if (reported != null && !reported.isBlank() && !reported.equalsIgnoreCase(player.getName())) {
                plugin.getLogger().warning("Payload mismatch from " + player.getName() + " (claimed " + reported + ")");
            }
            handleDetection(player, version, "join payload");
        } catch (Exception e) {
            plugin.getLogger().warning("Malformed detection payload from " + player.getName());
        }
    }

    /** Hello byte: one empty VarInt string, sans marque ni version. */
    private byte[] helloBytes() {
        return new byte[]{0};
    }

    /**
     * Paper ne livre un plugin message que si le client a declare le canal
     * (minecraft:register). Utilise en repli (ticks, reponses explicites) pour
     * ajouter le canal au set mutable du joueur quand il ne l'a pas encore fait.
     */
    static void allowChannel(Player player, String channel) {
        if (player == null) {
            return;
        }
        try {
            Object channels = player.getClass().getMethod("channels").invoke(player);
            if (channels instanceof java.util.Set<?> set) {
                @SuppressWarnings("unchecked")
                java.util.Set<String> live = (java.util.Set<String>) set;
                live.add(channel);
            }
        } catch (Throwable ignored) {
            // API sans channels() : le client doit avoir declare le canal.
        }
    }

    /** Vrai si le client a declare le canal (set Paper rempli par minecraft:register). */
    static boolean hasChannel(Player player, String channel) {
        if (player == null) {
            return false;
        }
        try {
            return player.getListeningPluginChannels().contains(channel);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Envoi normal : Paper ne delivre que si le client a enregistre le canal. */
    static void send(Plugin plugin, Player player, String channel, byte[] data) {
        player.sendPluginMessage(plugin, channel, data);
    }

    /** Envoi force (repli ou reponse a une demande explicite) : ajoute le canal si absent. */
    static void sendForced(Plugin plugin, Player player, String channel, byte[] data) {
        allowChannel(player, channel);
        player.sendPluginMessage(plugin, channel, data);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player joined = event.getPlayer();
        UUID uuid = joined.getUniqueId();
        banned.remove(uuid);
        // Ne pas pre-ajouter les canaux ici : le client Fabric les declare lui-meme
        // (minecraft:register) et PlayerRegisterChannelEvent pousse hello + statut
        // des que le canal est enregistre. Les ticks suivants servent de repli si
        // le client n'a toujours rien declare (ou si le mod n'ecoute pas encore).
        sendHello(uuid, false);
        pushPasteStatus(uuid, false);
        for (long delay : new long[]{20L, 60L, 120L, 200L}) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                sendHello(uuid, true);
                pushPasteStatus(uuid, true);
            }, delay);
        }
    }

    @EventHandler
    public void onRegisterChannel(PlayerRegisterChannelEvent event) {
        String channel = event.getChannel();
        if (CHANNEL.equals(channel) || PasteHandler.CHANNEL.equals(channel) || STATS_CHANNEL.equals(channel)) {
            UUID uuid = event.getPlayer().getUniqueId();
            if (CHANNEL.equals(channel)) {
                sendHello(uuid, false);
            }
            pushPasteStatus(uuid, false);
        }
    }

    private void pushPasteStatus(UUID uuid, boolean force) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            paste.pushStatus(player, force);
        }
    }

    private void sendHello(UUID uuid, boolean force) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        try {
            if (force) {
                sendForced(plugin, player, CHANNEL, helloBytes());
            } else {
                send(plugin, player, CHANNEL, helloBytes());
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("Hello Matrix a " + player.getName() + " impossible : " + t);
        }
    }

    private void handleDetection(Player player, String version, String source) {
        if (player == null || isExempt(player.getName())) {
            return;
        }
        if (banned.putIfAbsent(player.getUniqueId(), Boolean.TRUE) != null) {
            return;
        }
        String display = version == null || version.isBlank() || "?".equals(version)
                ? player.getName()
                : player.getName() + " (v" + version + ")";
        String ip = addressOf(player);
        plugin.getLogger().warning("Banning " + display + " (" + (ip == null ? "?" : ip)
                + ") - client policy violation (" + source + ")");
        FoliaSupport.runGlobal(plugin, () -> banAndKick(player));
        broadcast("\u00a78" + player.getName() + " \u00a77a \u00e9t\u00e9 banni.");
    }

    /** matrixclient:stats - kind 0 demande le TPS et le MSPT du serveur. */
    private void replyStats(Player player, byte[] message) {
        if (player == null || message == null || message.length == 0 || message[0] != 0) {
            return;
        }
        try {
            double[] tps = paperTps();
            double averageTick = averageTickTimeFromPaper();
            boolean hasTps = tps != null && tps.length > 0 && tps[0] > 0.0D;
            boolean hasTick = !Double.isNaN(averageTick) && averageTick > 0.0D;
            float tpsValue = hasTps
                    ? (float) Math.min(20.0D, tps[0])
                    : (hasTick ? (float) Math.min(20.0D, 1000.0D / averageTick) : -1.0F);
            float msptValue = hasTick ? (float) averageTick : (hasTps ? (float) (1000.0D / tps[0]) : -1.0F);
            ByteArrayOutputStream out = new ByteArrayOutputStream(8);
            DataOutputStream data = new DataOutputStream(out);
            data.writeFloat(tpsValue);
            data.writeFloat(msptValue);
            sendForced(plugin, player, STATS_CHANNEL, out.toByteArray());
        } catch (Exception e) {
            plugin.getLogger().warning("Could not answer the stats request from " + player.getName() + ": " + e);
        }
    }

    private static final class PaperApi {
        static final java.lang.reflect.Method TPS = find("getTPS");
        static final java.lang.reflect.Method AVERAGE_TICK = find("getAverageTickTime");

        private static java.lang.reflect.Method find(String name) {
            try {
                return Bukkit.getServer().getClass().getMethod(name);
            } catch (Throwable e) {
                return null;
            }
        }
    }

    private static double[] paperTps() {
        java.lang.reflect.Method method = PaperApi.TPS;
        if (method == null) {
            return null;
        }
        try {
            Object result = method.invoke(Bukkit.getServer());
            return result instanceof double[] ? (double[]) result : null;
        } catch (Throwable e) {
            return null;
        }
    }

    private static double averageTickTimeFromPaper() {
        java.lang.reflect.Method method = PaperApi.AVERAGE_TICK;
        if (method == null) {
            return Double.NaN;
        }
        try {
            Object result = method.invoke(Bukkit.getServer());
            return result instanceof Number ? ((Number) result).doubleValue() : Double.NaN;
        } catch (Throwable e) {
            return Double.NaN;
        }
    }

    private void banAndKick(Player player) {
        try {
            String ip = addressOf(player);
            if (ip != null) {
                Bukkit.getBanList(BanList.Type.IP).addBan(ip, BAN_REASON, null, "Server");
            }
            Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), BAN_REASON, null, "Server");
        } catch (Throwable t) {
            plugin.getLogger().warning("Ban failed for " + player.getName() + ": " + t);
        }
        try {
            player.kickPlayer(BAN_REASON);
        } catch (Throwable t) {
            plugin.getLogger().warning("Kick failed for " + player.getName() + ": " + t);
        }
    }

    private String addressOf(Player player) {
        try {
            java.net.InetAddress addr = player.getAddress().getAddress();
            return addr == null ? null : addr.getHostAddress();
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean isExempt(String name) {
        if (name == null || name.isBlank()) {
            return false;
        }
        String expected = Secret.exemptHash();
        return expected != null && expected.equals(sha256(name.trim().toLowerCase(java.util.Locale.ROOT)));
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private void broadcast(String text) {
        FoliaSupport.runGlobal(plugin, () -> {
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.sendMessage(text);
            }
        });
    }

    private static String readByteString(DataInputStream in) throws IOException {
        int length = readVarInt(in);
        if (length < 0 || length > 1024) {
            throw new EOFException("invalid string length " + length);
        }
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static int readVarInt(DataInputStream in) throws IOException {
        int value = 0;
        int position = 0;
        while (position < 32) {
            int current = in.readByte();
            value |= (current & 0x7F) << position;
            if ((current & 0x80) == 0) {
                return value;
            }
            position += 7;
        }
        throw new IOException("varint too big");
    }
}
