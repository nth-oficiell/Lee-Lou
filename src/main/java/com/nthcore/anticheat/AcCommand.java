package com.nthcore.anticheat;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /ac : alertes, informations, rechargement et test des compteurs. */
public final class AcCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final AntiCheatModule module;

    public AcCommand(NTHCore plugin, AntiCheatModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                info(sender);
                return true;
            }
            if (!player.hasPermission("nthcore.ac.alerts")) {
                plugin.msg().send(player, "ac.no-permission");
                return true;
            }
            PlayerData data = module.data(player);
            data.toggleAlerts();
            plugin.msg().send(player, data.alerts() ? "ac.enabled" : "ac.disabled");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "info" -> info(sender);
            case "reload" -> {
                if (!sender.hasPermission("nthcore.ac.admin")) {
                    plugin.msg().send(sender, "ac.no-permission");
                    return true;
                }
                plugin.cfg().main().reload();
                plugin.msg().send(sender, "ac.reloaded");
            }
            case "log" -> {
                if (!sender.hasPermission("nthcore.ac.admin")) {
                    plugin.msg().send(sender, "ac.no-permission");
                    return true;
                }
                if (args.length < 2) {
                    plugin.msg().send(sender, "general.usage", "usage", "/ac log <joueur>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                PlayerData data = target == null ? null : module.data(target);
                if (data == null) {
                    plugin.msg().send(sender, "general.target-offline");
                    return true;
                }
                var recent = data.recentFlags(10);
                if (recent.isEmpty()) {
                    plugin.msg().send(sender, "ac.log-empty", "player", target.getName());
                    return true;
                }
                plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&c[AC] &7Historique de &f"
                        + target.getName());
                for (PlayerData.Flag flag : recent) {
                    long seconds = Math.max(0, (System.currentTimeMillis() - flag.time()) / 1000L);
                    plugin.msg().sendRaw(sender, "&8- &c" + flag.type().display()
                            + " &7il y a &f" + seconds + "s &8(" + flag.info() + ")");
                }
            }
            case "reset" -> {
                if (!sender.hasPermission("nthcore.ac.admin")) {
                    plugin.msg().send(sender, "ac.no-permission");
                    return true;
                }
                if (args.length < 2) {
                    plugin.msg().send(sender, "general.usage", "usage", "/ac reset <joueur>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    plugin.msg().send(sender, "general.target-offline");
                    return true;
                }
                module.data(target).reset();
                plugin.msg().send(sender, "ac.reset", "player", target.getName());
            }
            case "test" -> {
                if (!sender.hasPermission("nthcore.ac.admin")) {
                    plugin.msg().send(sender, "ac.no-permission");
                    return true;
                }
                if (args.length < 2) {
                    plugin.msg().send(sender, "general.usage", "usage", "/ac test <joueur>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
                    return true;
                }
                PlayerData data = module.data(target);
                plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&c[AC] &f" + target.getName()
                        + " &7violations=&c" + data.totalViolations()
                        + " &7cps=&f" + data.cps()
                        + " &7reach=&f" + String.format(Locale.ROOT, "%.2f", data.averageReach())
                        + " &7totems=&f" + data.totems());
                for (CheckType type : CheckType.values()) {
                    if (data.count(type) > 0) {
                        plugin.msg().sendRaw(sender, "&8- &c" + type.display() + " &7x" + data.count(type)
                                + (data.lastInfo(type).isEmpty() ? "" : " &8(" + data.lastInfo(type) + ")"));
                    }
                }
            }
            default -> plugin.msg().send(sender, "ac.unknown");
        }
        return true;
    }

    private void info(CommandSender sender) {
        boolean enabled = module.enabled();
        plugin.msg().send(sender, "ac.info",
                "state", enabled ? "actif" : "desactive",
                "checks", module.checkCount(),
                "flagged", module.flagged());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String sub : List.of("info", "reload", "test", "log", "reset")) {
                if (sub.startsWith(prefix)) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("test")
                || args[0].equalsIgnoreCase("log") || args[0].equalsIgnoreCase("reset"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return List.of();
    }
}
