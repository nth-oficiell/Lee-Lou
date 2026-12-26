package com.churos.social;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /report <joueur> <raison> : signalement envoye au staff. */
public final class ReportCommand implements CommandExecutor, TabCompleter {

    private static final long COOLDOWN_MS = 60_000L;

    private final ChurosSMP plugin;
    private final SocialModule module;

    public ReportCommand(ChurosSMP plugin, SocialModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player reporter)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!reporter.hasPermission("churos.report")) {
            plugin.msg().send(reporter, "general.no-permission");
            return true;
        }
        if (args.length < 2) {
            plugin.msg().send(reporter, "general.usage", "usage", "/report <joueur> <raison>");
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(reporter, "general.player-not-found", "player", args[0]);
            return true;
        }
        if (target.equals(reporter)) {
            plugin.msg().send(reporter, "report.self");
            return true;
        }
        String reason = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim();
        if (reason.length() < 3) {
            plugin.msg().send(reporter, "report.reason-short");
            return true;
        }
        if (reason.length() > 200) {
            reason = reason.substring(0, 200);
        }
        long now = System.currentTimeMillis();
        long until = module.reportCooldowns().getOrDefault(reporter.getUniqueId(), 0L);
        if (now < until) {
            plugin.msg().send(reporter, "report.cooldown",
                    "time", com.churos.core.Text.duration(until - now));
            return true;
        }
        try {
            long id = module.reports().create(reporter, target, reason);
            module.reportCooldowns().put(reporter.getUniqueId(), now + COOLDOWN_MS);
            plugin.msg().send(reporter, "report.sent", "player", target.getName());
            plugin.msg().sendRaw(reporter, plugin.msg().prefix() + "&8Report &f#" + id
                    + " &8- &7merci, le staff va verifier.");
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff.hasPermission("churos.report.notify")) {
                    plugin.msg().send(staff, "report.notify",
                            "player", target.getName(), "reason", reason);
                    plugin.msg().sendRaw(staff, plugin.msg().prefix() + "&8#" + id + " &7par &f"
                            + reporter.getName() + " &8-> &f" + target.getName());
                }
            }
        } catch (RuntimeException e) {
            plugin.msg().send(reporter, "general.database-error");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }
}
