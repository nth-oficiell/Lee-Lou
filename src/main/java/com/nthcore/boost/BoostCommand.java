package com.nthcore.boost;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /boosty : multiplicateurs x2 argent, XP, shards. */
public final class BoostCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final BoostModule module;

    public BoostCommand(NTHCore plugin, BoostModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("info") || args[0].equalsIgnoreCase("list")) {
            info(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("clear") || args[0].equalsIgnoreCase("off")) {
            if (!sender.hasPermission("nthcore.boost.admin")) {
                plugin.msg().send(sender, "general.no-permission");
                return true;
            }
            String key = args.length >= 2 ? keyOf(args[1]) : module.keyOf(sender);
            if (key == null) {
                plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
                return true;
            }
            module.clear(key);
            plugin.msg().send(sender, "boost.cleared", "target", BoostModule.targetName(key));
            return true;
        }
        if (!sender.hasPermission("nthcore.boost.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length < 4) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/boosty <joueur|all> <money|xp|shards|all> <multiplicateur> <duree>");
            return true;
        }
        String key = keyOf(args[0]);
        if (key == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[0]);
            return true;
        }
        String typeArg = args[1].toLowerCase(Locale.ROOT);
        List<BoostModule.Type> types = new ArrayList<>();
        if (typeArg.equals("all") || typeArg.equals("tout")) {
            types.addAll(List.of(BoostModule.Type.values()));
        } else {
            BoostModule.Type type = BoostModule.Type.parse(typeArg);
            if (type == null) {
                plugin.msg().send(sender, "general.usage", "usage",
                        "/boosty <joueur|all> <money|xp|shards|all> <multiplicateur> <duree>");
                return true;
            }
            types.add(type);
        }
        double multiplier;
        try {
            multiplier = Double.parseDouble(args[2].toLowerCase(Locale.ROOT).replace(',', '.')
                    .replace("x", ""));
        } catch (NumberFormatException e) {
            plugin.msg().send(sender, "general.invalid-number");
            return true;
        }
        if (multiplier <= 0 || Double.isNaN(multiplier) || Double.isInfinite(multiplier)) {
            plugin.msg().send(sender, "general.invalid-number");
            return true;
        }
        long duration;
        try {
            duration = Text.parseDuration(args[3]);
        } catch (IllegalArgumentException e) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/boosty <joueur|all> <money|xp|shards|all> <multiplicateur> <duree>");
            return true;
        }
        for (BoostModule.Type type : types) {
            module.set(key, type, multiplier, duration);
        }
        String targetName = BoostModule.targetName(key);
        String multLabel = "x" + (multiplier == Math.rint(multiplier)
                ? String.valueOf((long) multiplier) : String.valueOf(multiplier));
        plugin.msg().send(sender, "boost.activated",
                "target", targetName, "type", typeArg, "multiplier", multLabel,
                "duration", Text.duration(duration));
        plugin.msg().broadcast("boost.broadcast",
                "target", targetName, "type", typeArg, "multiplier", multLabel,
                "duration", Text.duration(duration));
        Fx.success(sender instanceof Player player ? player : null);
        return true;
    }

    private void info(CommandSender sender) {
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&b&lBoosty &8— &7multiplicateurs actifs");
        var all = module.all();
        if (all.isEmpty()) {
            plugin.msg().send(sender, "boost.none");
            return;
        }
        long now = System.currentTimeMillis();
        for (var entry : all.entrySet()) {
            EnumMap<BoostModule.Type, BoostModule.Active> map = entry.getValue();
            for (var boost : map.entrySet()) {
                long left = Math.max(0, boost.getValue().until() - now);
                plugin.msg().sendRaw(sender, "&8• &f" + BoostModule.targetName(entry.getKey())
                        + " &8| &b" + boost.getKey().label
                        + " &8x&f" + boost.getValue().multiplier()
                        + " &8| &7encore &f" + Text.duration(left));
            }
        }
    }

    private String keyOf(String input) {
        if (input == null) {
            return null;
        }
        if (input.equalsIgnoreCase("all") || input.equalsIgnoreCase("global")
                || input.equalsIgnoreCase("serveur") || input.equalsIgnoreCase("*")) {
            return BoostModule.GLOBAL;
        }
        UUID uuid = Players.find(plugin, input);
        if (uuid == null) {
            return null;
        }
        plugin.accounts().get(uuid, input);
        return uuid.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("all", "info", "clear"));
            for (Player online : Bukkit.getOnlinePlayers()) {
                options.add(online.getName());
            }
            return filter(options, args[0]);
        }
        if (args.length == 2) {
            return filter(List.of("money", "xp", "shards", "all"), args[1]);
        }
        if (args.length == 3) {
            return filter(List.of("2", "3", "5"), args[2]);
        }
        if (args.length == 4) {
            return filter(List.of("1h", "6h", "1j", "7j"), args[3]);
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
