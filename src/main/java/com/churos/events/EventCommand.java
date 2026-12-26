package com.churos.events;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /event <meteorite|invasion|stop|status> */
public final class EventCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("meteorite", "invasion", "stop", "status");

    private final ChurosSMP plugin;
    private final EventModule module;

    public EventCommand(ChurosSMP plugin, EventModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.event.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.msg().send(sender, "general.usage", "usage", "/event <meteorite|invasion|stop|status>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "meteorite", "meteor" -> {
                if (!module.meteorite(sender)) {
                    plugin.msg().send(sender, "events.meteorite.none");
                }
            }
            case "invasion" -> module.startInvasion(sender);
            case "stop", "arreter" -> module.stopInvasion(sender);
            case "status", "info" -> module.status(sender);
            default -> plugin.msg().send(sender, "general.usage", "usage", "/event <meteorite|invasion|stop|status>");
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
        for (String sub : SUBS) {
            if (sub.startsWith(prefix)) {
                out.add(sub);
            }
        }
        return out;
    }
}
