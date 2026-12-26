package com.churos.social;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Locale;

/** /reports : consultation et traitement des signalements. */
public final class ReportsCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final SocialModule module;

    public ReportsCommand(ChurosSMP plugin, SocialModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.reports")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length >= 1 && (args[0].equalsIgnoreCase("close") || args[0].equalsIgnoreCase("open"))) {
            if (args.length < 2) {
                plugin.msg().send(sender, "general.usage", "usage", "/reports " + args[0] + " <id>");
                return true;
            }
            long id;
            try {
                id = Long.parseLong(args[1]);
            } catch (NumberFormatException e) {
                plugin.msg().send(sender, "general.invalid-number");
                return true;
            }
            try {
                boolean close = args[0].equalsIgnoreCase("close");
                ReportDao.Report report = module.reports().byId(id);
                if (report == null) {
                    plugin.msg().send(sender, "report.unknown", "id", id);
                    return true;
                }
                if (close) {
                    module.reports().setStatus(id, "HANDLED", sender.getName());
                    plugin.msg().send(sender, "report.closed", "id", id);
                } else {
                    module.reports().setStatus(id, "OPEN", null);
                    plugin.msg().send(sender, "report.reopened", "id", id);
                }
            } catch (RuntimeException e) {
                plugin.msg().send(sender, "general.database-error");
            }
            return true;
        }
        try {
            List<ReportDao.Report> reports = module.reports().latestOpen(10);
            plugin.msg().send(sender, "report.list-header", "count", reports.size());
            if (reports.isEmpty()) {
                plugin.msg().send(sender, "report.list-empty");
                return true;
            }
            for (ReportDao.Report report : reports) {
                plugin.msg().send(sender, "report.list-entry",
                        "id", report.id(),
                        "player", report.targetName(),
                        "reason", report.reason());
                plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&8  par &f"
                        + report.reporterName() + "&8, il y a &7"
                        + Text.duration(System.currentTimeMillis() - report.created()));
            }
        } catch (RuntimeException e) {
            plugin.msg().send(sender, "general.database-error");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return List.of("close", "open", "list").stream()
                    .filter(value -> value.startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
