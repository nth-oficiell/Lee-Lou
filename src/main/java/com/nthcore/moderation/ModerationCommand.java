package com.nthcore.moderation;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import com.nthcore.model.Sanction;
import com.nthcore.model.Sanction.SanctionType;
import com.nthcore.moderation.gui.HistoryGui;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Toutes les commandes de moderation, enregistrees une a une dans le module. */
public final class ModerationCommand implements CommandExecutor, TabCompleter {

    private static final String DEFAULT_REASON = "Aucune raison indiquée";
    private static final List<String> DURATIONS = List.of("30m", "1h", "6h", "12h", "1j", "3j", "7j", "30j");

    private final NTHCore plugin;
    private final ModerationModule module;
    private final Map<UUID, Long> annonceCooldowns = new ConcurrentHashMap<>();

    public ModerationCommand(NTHCore plugin, ModerationModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "ban" -> ban(sender, args, false);
            case "tempban" -> ban(sender, args, true);
            case "unban" -> unban(sender, args);
            case "banip" -> banIp(sender, args);
            case "unbanip" -> unbanIp(sender, args);
            case "mute" -> mute(sender, args, false);
            case "tempmute" -> mute(sender, args, true);
            case "unmute" -> unmute(sender, args);
            case "kick" -> kick(sender, args);
            case "freeze" -> freeze(sender, args);
            case "pop" -> pop(sender, args);
            case "warn" -> warn(sender, args);
            case "history" -> history(sender, args);
            case "staffchat" -> staffChat(sender, args);
            case "annonce" -> annonce(sender, args);
            case "alt" -> alt(sender, args);
            default -> true;
        };
    }

    // ------------------------------------------------------------------- bans

    private boolean ban(CommandSender sender, String[] args, boolean temporary) {
        if (!require(sender, temporary ? "nthcore.mod.tempban" : "nthcore.mod.ban")) {
            return true;
        }
        String usage = temporary ? "/tempban <joueur> <duree> <raison>" : "/ban <joueur> <raison>";
        if (args.length < (temporary ? 2 : 1)) {
            return usage(sender, usage);
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            return notFound(sender, args[0]);
        }
        if (protectedTarget(sender, target)) {
            return true;
        }
        if (plugin.sanctionsDao().active(target, SanctionType.BAN) != null) {
            plugin.msg().send(sender, "moderation.ban.already");
            return true;
        }

        Long expiresAt = null;
        String durationLabel = "permanent";
        int reasonStart = 1;
        if (temporary) {
            try {
                long millis = Text.parseDuration(args[1]);
                expiresAt = System.currentTimeMillis() + millis;
                durationLabel = Text.duration(millis);
            } catch (IllegalArgumentException e) {
                return usage(sender, usage);
            }
            reasonStart = 2;
        }
        String reason = reason(args, reasonStart);
        String targetName = displayName(target, args[0]);

        plugin.sanctionsDao().create(target, targetName, SanctionType.BAN, reason, sender.getName(), expiresAt, null);
        kick(target, plugin.msg().text("moderation.ban.target", "reason", reason
                + (temporary ? " &8(&7" + durationLabel + "&8)" : "")));

        if (temporary) {
            broadcast("moderation.tempban.broadcast", "player", targetName, "staff", sender.getName(),
                    "duration", durationLabel, "reason", reason);
            plugin.msg().send(sender, "moderation.tempban.success", "player", targetName, "duration", durationLabel);
        } else {
            broadcast("moderation.ban.broadcast", "player", targetName, "staff", sender.getName(), "reason", reason);
            plugin.msg().send(sender, "moderation.ban.success", "player", targetName);
        }
        Fx.success(sender instanceof Player player ? player : null);
        return true;
    }

    private boolean unban(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.unban")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/unban <joueur>");
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            plugin.msg().send(sender, "moderation.unban.none");
            return true;
        }
        if (plugin.sanctionsDao().deactivate(target, SanctionType.BAN) == 0) {
            plugin.msg().send(sender, "moderation.unban.none");
            return true;
        }
        plugin.msg().send(sender, "moderation.unban.success", "player", displayName(target, args[0]));
        return true;
    }

    private boolean banIp(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.banip")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/banip <joueur> [raison]");
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            return notFound(sender, args[0]);
        }
        if (protectedTarget(sender, target)) {
            return true;
        }
        String ip = addressOf(target);
        if (ip == null) {
            plugin.msg().send(sender, "moderation.ip.none");
            return true;
        }
        if (plugin.sanctionsDao().activeByIpValue(ip) != null) {
            plugin.msg().send(sender, "moderation.ban.already");
            return true;
        }
        String reason = reason(args, 1);
        String targetName = displayName(target, args[0]);
        plugin.sanctionsDao().create(target, targetName, SanctionType.IPBAN, reason, sender.getName(), null, ip);
        kick(target, plugin.msg().text("moderation.ban.target", "reason", reason));
        plugin.msg().send(sender, "moderation.ipban.success", "ip", ip);
        broadcast("moderation.ban.broadcast", "player", targetName, "staff", sender.getName(), "reason", reason);
        return true;
    }

    private boolean unbanIp(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.unbanip")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/unbanip <ip|joueur>");
        }
        String ip = args[0];
        if (!ip.contains(".") && !ip.contains(":")) {
            UUID target = Players.find(plugin, args[0]);
            ip = target == null ? null : addressOf(target);
        }
        if (ip == null) {
            plugin.msg().send(sender, "moderation.ip.none");
            return true;
        }
        if (plugin.sanctionsDao().deactivateIp(ip) == 0) {
            plugin.msg().send(sender, "moderation.ipban.none");
            return true;
        }
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&aBannissement IP retiré pour &f" + ip + "&a.");
        return true;
    }

    // ------------------------------------------------------------------ mutes

    private boolean mute(CommandSender sender, String[] args, boolean temporary) {
        if (!require(sender, temporary ? "nthcore.mod.tempmute" : "nthcore.mod.mute")) {
            return true;
        }
        String usage = temporary ? "/tempmute <joueur> <duree> [raison]" : "/mute <joueur> [raison]";
        if (args.length < (temporary ? 2 : 1)) {
            return usage(sender, usage);
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            return notFound(sender, args[0]);
        }
        if (protectedTarget(sender, target)) {
            return true;
        }
        if (plugin.sanctionsDao().active(target, SanctionType.MUTE) != null) {
            plugin.msg().send(sender, "moderation.mute.already");
            return true;
        }
        Long expiresAt = null;
        String durationLabel = "permanent";
        int reasonStart = 1;
        if (temporary) {
            try {
                long millis = Text.parseDuration(args[1]);
                expiresAt = System.currentTimeMillis() + millis;
                durationLabel = Text.duration(millis);
            } catch (IllegalArgumentException e) {
                return usage(sender, usage);
            }
            reasonStart = 2;
        }
        String reason = reason(args, reasonStart);
        String targetName = displayName(target, args[0]);
        plugin.sanctionsDao().create(target, targetName, SanctionType.MUTE, reason, sender.getName(), expiresAt, null);

        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            plugin.msg().send(online, "moderation.mute.target", "reason", reason
                    + (temporary ? " &8(&7" + durationLabel + "&8)" : ""));
            Fx.error(online);
        }
        plugin.msg().send(sender, "moderation.mute.success", "player", targetName);
        broadcast("moderation.mute.broadcast", "player", targetName, "staff", sender.getName());
        return true;
    }

    private boolean unmute(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.unmute")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/unmute <joueur>");
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null || plugin.sanctionsDao().deactivate(target, SanctionType.MUTE) == 0) {
            plugin.msg().send(sender, "moderation.mute.none");
            return true;
        }
        plugin.msg().send(sender, "moderation.mute.unmuted", "player", displayName(target, args[0]));
        return true;
    }

    // ------------------------------------------------------------------- kick

    private boolean kick(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.kick")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/kick <joueur> [raison]");
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(sender, "general.target-offline");
            return true;
        }
        if (protectedTarget(sender, target.getUniqueId())) {
            return true;
        }
        String reason = reason(args, 1);
        long id = plugin.sanctionsDao().create(target.getUniqueId(), target.getName(), SanctionType.KICK, reason,
                sender.getName(), null, addressOf(target.getUniqueId()));
        plugin.sanctionsDao().deactivate(id);
        target.kickPlayer(Text.color(plugin.msg().text("moderation.kick.target", "reason", reason)));
        plugin.msg().send(sender, "moderation.kick.success", "player", target.getName());
        broadcast("moderation.kick.broadcast", "player", target.getName(), "staff", sender.getName());
        return true;
    }

    // ----------------------------------------------------------------- freeze

    private boolean freeze(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.freeze")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/freeze <joueur>");
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(sender, "general.target-offline");
            return true;
        }
        if (protectedTarget(sender, target.getUniqueId())) {
            return true;
        }
        boolean nowFrozen = module.toggleFrozen(target.getUniqueId());
        if (nowFrozen) {
            plugin.msg().send(target, "moderation.freeze.target");
            Fx.title(target, "&b&lImmobilise", "&7Ne bouge pas, le staff arrive.", 5, 60, 10);
            plugin.msg().send(sender, "moderation.freeze.success", "player", target.getName());
        } else {
            plugin.msg().send(sender, "moderation.freeze.unfrozen", "player", target.getName());
            plugin.msg().sendRaw(target, plugin.msg().prefix() + "&aTu n'es plus immobilisé.");
        }
        return true;
    }

    // -------------------------------------------------------------------- pop

    private boolean pop(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.pop")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/pop <joueur>");
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null || !target.isOnline()) {
            plugin.msg().send(sender, "general.target-offline");
            return true;
        }
        if (protectedTarget(sender, target.getUniqueId())) {
            return true;
        }
        if (target.isDead()) {
            plugin.msg().send(sender, "general.target-offline");
            return true;
        }
        if (module.popCheck() != null) {
            module.popCheck().run(sender, target);
        }
        return true;
    }

    // ------------------------------------------------------------------- warn

    private boolean warn(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.warn")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/warn <joueur> <raison>");
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            return notFound(sender, args[0]);
        }
        if (protectedTarget(sender, target)) {
            return true;
        }
        String reason = reason(args, 1);
        String targetName = displayName(target, args[0]);
        plugin.sanctionsDao().create(target, targetName, SanctionType.WARN, reason, sender.getName(), null, null);
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            plugin.msg().send(online, "moderation.warn.target", "reason", reason);
            Fx.error(online);
        }
        broadcast("moderation.warn.broadcast", "player", targetName, "staff", sender.getName(), "reason", reason);
        plugin.msg().send(sender, "moderation.warn.success", "player", targetName);
        return true;
    }

    // ---------------------------------------------------------------- annonce

    private boolean annonce(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.annonce")) {
            return true;
        }
        if (args.length == 0) {
            return usage(sender, "/annonce [titre <titre> |] <message>");
        }
        String title = null;
        String body;
        if (args[0].equalsIgnoreCase("titre") || args[0].equalsIgnoreCase("title")) {
            if (args.length < 3) {
                return usage(sender, "/annonce titre <titre> | <message>");
            }
            String rest = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
            String parsedTitle;
            String parsedBody;
            int separator = rest.indexOf('|');
            if (separator >= 0) {
                parsedTitle = rest.substring(0, separator).trim();
                parsedBody = rest.substring(separator + 1).trim();
            } else if (rest.startsWith("\"")) {
                int end = rest.indexOf('"', 1);
                if (end < 0) {
                    return usage(sender, "/annonce titre \"<titre>\" <message>");
                }
                parsedTitle = rest.substring(1, end).trim();
                parsedBody = rest.substring(end + 1).trim();
            } else {
                int space = rest.indexOf(' ');
                if (space < 0) {
                    return usage(sender, "/annonce titre <titre> | <message>");
                }
                parsedTitle = rest.substring(0, space).trim();
                parsedBody = rest.substring(space + 1).trim();
            }
            if (parsedTitle.isEmpty() || parsedBody.isEmpty()) {
                return usage(sender, "/annonce titre <titre> | <message>");
            }
            title = parsedTitle;
            body = parsedBody;
        } else {
            body = String.join(" ", args);
        }
        long now = System.currentTimeMillis();
        annonceCooldowns.entrySet().removeIf(entry -> entry.getValue() <= now);
        if (!sender.hasPermission("nthcore.admin")) {
            long cooldownMs = Math.max(0, plugin.cfg().main().integer("moderation.annonce-cooldown-seconds", 30)) * 1000L;
            if (sender instanceof Player player && cooldownMs > 0) {
                Long until = annonceCooldowns.get(player.getUniqueId());
                if (until != null && until > now) {
                    plugin.msg().send(player, "moderation.annonce.cooldown", "time", Text.duration(until - now));
                    return true;
                }
                annonceCooldowns.put(player.getUniqueId(), now + cooldownMs);
            }
        }
        String message = Text.color("&8[&b&lAnnonce&8] &f" + body);
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(message);
            if (title != null) {
                Fx.title(online, "&b&l" + Text.color(title), "&f" + Text.color(body), 10, 60, 10);
            }
        }
        plugin.getServer().getConsoleSender().sendMessage(message);
        return true;
    }

    // -------------------------------------------------------------------- alt

    private boolean alt(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.alt")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/alt <joueur>");
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            return notFound(sender, args[0]);
        }
        String name = displayName(target, args[0]);
        List<String> ips = plugin.sanctionsDao().knownIps(target);
        plugin.msg().sendRaw(sender, "&8— &c&lComptes liés à &f" + name + " &8—");
        if (ips.isEmpty()) {
            plugin.msg().send(sender, "moderation.alt.none", "player", name);
            return true;
        }
        plugin.msg().sendRaw(sender, "&7IP connues : &f" + String.join(", ", ips));
        List<com.nthcore.storage.SanctionsDao.LinkedAccount> linked = plugin.sanctionsDao().linkedAccounts(target);
        if (linked.isEmpty()) {
            plugin.msg().send(sender, "moderation.alt.none", "player", name);
            return true;
        }
        for (com.nthcore.storage.SanctionsDao.LinkedAccount account : linked) {
            Player online = Bukkit.getPlayer(account.uuid());
            String accountName = account.name() == null || account.name().isBlank()
                    ? account.uuid().toString().substring(0, 8) : account.name();
            plugin.msg().sendRaw(sender, "&8• &f" + accountName
                    + (online != null ? " &a(en ligne)" : " &7(hors ligne)")
                    + " &8| &7derniere activite : &f" + Text.date(account.updated()));
        }
        return true;
    }

    // --------------------------------------------------------------- history

    private boolean history(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.history")) {
            return true;
        }
        if (args.length < 1) {
            return usage(sender, "/history <joueur>");
        }
        UUID target = Players.find(plugin, args[0]);
        if (target == null) {
            return notFound(sender, args[0]);
        }
        String name = displayName(target, args[0]);
        List<Sanction> sanctions = plugin.sanctionsDao().history(target);
        if (sender instanceof Player player) {
            new HistoryGui(plugin, player, target, name).open();
            return true;
        }
        plugin.msg().sendRaw(sender, "&8— &cSanctions de &f" + name + " &8(" + sanctions.size() + ") —");
        if (sanctions.isEmpty()) {
            plugin.msg().sendRaw(sender, plugin.msg().raw("moderation.history.empty"));
            return true;
        }
        for (Sanction sanction : sanctions) {
            plugin.msg().sendRaw(sender, "&8• &f" + sanction.type() + " &8| &7"
                    + (sanction.reason() == null ? "-" : sanction.reason())
                    + " &8| &7par &f" + sanction.staff()
                    + " &8| &7" + sanction.durationLabel()
                    + (sanction.currentlyActive() ? " &8| &aactive" : " &8| &8terminée"));
        }
        return true;
    }

    // -------------------------------------------------------------- staffchat

    private boolean staffChat(CommandSender sender, String[] args) {
        if (!require(sender, "nthcore.mod.staffchat")) {
            return true;
        }
        if (args.length == 0) {
            return usage(sender, "/staffchat <message>");
        }
        String message = String.join(" ", args);
        String format = plugin.msg().text("moderation.staffchat.format", "player", sender.getName(), "message", message);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission("nthcore.mod.staffchat")) {
                online.sendMessage(format);
            }
        }
        plugin.getServer().getConsoleSender().sendMessage(format);
        return true;
    }

    // ---------------------------------------------------------------- helpers

    private boolean require(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        plugin.msg().send(sender, "general.no-permission");
        return false;
    }

    private boolean usage(CommandSender sender, String usage) {
        plugin.msg().send(sender, "general.usage", "usage", usage);
        return true;
    }

    private boolean notFound(CommandSender sender, String name) {
        plugin.msg().send(sender, "general.player-not-found", "player", name);
        return true;
    }

    private boolean protectedTarget(CommandSender sender, UUID target) {
        Player online = Bukkit.getPlayer(target);
        if (online != null && online.hasPermission("nthcore.admin") && !sender.hasPermission("nthcore.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        return false;
    }

    private String reason(String[] args, int from) {
        if (args.length <= from) {
            return DEFAULT_REASON;
        }
        String reason = String.join(" ", java.util.Arrays.copyOfRange(args, from, args.length)).trim();
        return reason.isEmpty() ? DEFAULT_REASON : reason;
    }

    private String displayName(UUID uuid, String fallback) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            return online.getName();
        }
        String stored = plugin.accounts().nameOf(uuid);
        return stored == null || stored.isBlank() ? fallback : stored;
    }

    private String addressOf(UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null && online.getAddress() != null && online.getAddress().getAddress() != null) {
            String ip = online.getAddress().getAddress().getHostAddress();
            plugin.sanctionsDao().saveIp(uuid, ip);
            return ip;
        }
        return plugin.sanctionsDao().ipOf(uuid);
    }

    private void kick(UUID uuid, String message) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            online.kickPlayer(Text.color(message));
        }
    }

    private void broadcast(String key, Object... placeholders) {
        if (plugin.cfg().main().bool("moderation.broadcast-sanctions", true)) {
            plugin.msg().broadcast(key, placeholders);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[0]);
        }
        if (args.length == 2 && (name.equals("tempban") || name.equals("tempmute"))) {
            return filter(DURATIONS, args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(value);
            }
        }
        return out;
    }
}
