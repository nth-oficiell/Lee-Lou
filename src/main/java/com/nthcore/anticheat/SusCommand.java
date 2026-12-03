package com.nthcore.anticheat;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /sus : fiche complete d'un joueur (combat, totems, violations, blocs). */
public final class SusCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final AntiCheatModule module;

    public SusCommand(NTHCore plugin, AntiCheatModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nthcore.sus")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.msg().send(sender, "general.usage", "usage", "/sus <joueur>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[0]);
            return true;
        }
        PlayerData data = module.dataOrCreate(target);
        plugin.msg().send(sender, "sus.summary",
                "player", target.getName(),
                "ping", target.getPing(),
                "cps", data.cps(),
                "reach", String.format(Locale.ROOT, "%.2f", data.averageReach()),
                "violations", data.totalViolations(),
                "totems", data.totems(),
                "placed", data.placedCount(),
                "broken", data.brokenCount(),
                "kills", data.kills(),
                "deaths", data.deaths(),
                "health", Math.round(target.getHealth()),
                "food", target.getFoodLevel(),
                "gamemode", target.getGameMode().name());

        if (sender instanceof Player viewer) {
            new SusGui(plugin, module, viewer, target, data).open();
        } else {
            for (CheckType type : CheckType.values()) {
                plugin.msg().sendRaw(sender, "&8- &c" + type.display() + " &7x" + data.count(type)
                        + (data.lastInfo(type).isEmpty() ? "" : " &8(" + data.lastInfo(type) + ")"));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
        }
        return List.of();
    }
}
