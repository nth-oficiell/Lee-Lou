package com.nthcore.maintenance;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /maintenance [on|off|toggle|message <texte>|status] */
public final class MaintenanceCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;

    public MaintenanceCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nthcore.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        String sub = args.length == 0 ? "toggle" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "on", "activer", "enable" -> set(sender, true);
            case "off", "desactiver", "disable" -> set(sender, false);
            case "toggle", "basculer" -> set(sender, !plugin.cfg().main().bool("maintenance.enabled", false));
            case "message", "msg" -> {
                if (args.length < 2) {
                    plugin.msg().send(sender, "general.usage", "usage", "/maintenance message <texte>");
                    return true;
                }
                String message = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
                plugin.cfg().main().raw().set("maintenance.message", message);
                plugin.cfg().main().save();
                plugin.msg().send(sender, "maintenance.message-set", "message", Text.color(message));
            }
            case "status", "info" -> plugin.msg().send(sender, "maintenance.status",
                    "state", plugin.cfg().main().bool("maintenance.enabled", false)
                            ? plugin.msg().text("general.enabled") : plugin.msg().text("general.disabled"));
            default -> plugin.msg().send(sender, "general.usage", "usage",
                    "/maintenance <on|off|toggle|message <texte>|status>");
        }
        return true;
    }

    private void set(CommandSender sender, boolean enabled) {
        plugin.cfg().main().raw().set("maintenance.enabled", enabled);
        plugin.cfg().main().save();
        plugin.msg().send(sender, enabled ? "maintenance.enabled" : "maintenance.disabled");
        if (sender instanceof Player player) {
            Fx.success(player);
        }
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (online.hasPermission("nthcore.admin") && !online.equals(sender)) {
                plugin.msg().send(online, enabled ? "maintenance.enabled" : "maintenance.disabled");
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String option : List.of("on", "off", "toggle", "message", "status")) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(option);
                }
            }
            return out;
        }
        return List.of();
    }
}
