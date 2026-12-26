package com.churos.maintenance;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /maintenance-planifiee <duree|annuler|status> : planifie une maintenance. */
public final class MaintenanceScheduleCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final MaintenanceModule module;

    public MaintenanceScheduleCommand(ChurosSMP plugin, MaintenanceModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.msg().send(sender, "general.usage", "usage", "/maintenance-planifiee <duree|annuler|status>");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "annuler", "cancel", "off" -> {
                module.cancelSchedule();
                plugin.msg().send(sender, "maintenance.schedule-cancelled");
            }
            case "status", "info" -> {
                long scheduled = module.scheduledAt();
                if (scheduled <= 0) {
                    plugin.msg().send(sender, "maintenance.schedule-none");
                } else {
                    plugin.msg().send(sender, "maintenance.schedule-status",
                            "time", Text.timeUntil(scheduled));
                }
            }
            default -> {
                long millis;
                try {
                    millis = Text.parseDuration(args[0]);
                } catch (IllegalArgumentException e) {
                    plugin.msg().send(sender, "general.usage", "usage", "/maintenance-planifiee <duree|annuler|status>");
                    return true;
                }
                long now = System.currentTimeMillis();
                if (millis <= 0L || millis > Long.MAX_VALUE - now) {
                    plugin.msg().send(sender, "general.usage", "usage", "/maintenance-planifiee <duree|annuler|status>");
                    return true;
                }
                module.schedule(now + millis);
                plugin.msg().send(sender, "maintenance.schedule-set", "time", Text.duration(millis));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : List.of("annuler", "status", "5m", "30m", "1h")) {
            if (option.startsWith(prefix)) {
                out.add(option);
            }
        }
        return out;
    }
}
