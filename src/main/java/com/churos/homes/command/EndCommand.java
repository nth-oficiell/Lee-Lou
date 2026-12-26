package com.churos.homes.command;

import com.churos.ChurosSMP;
import com.churos.homes.Teleports;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /end <open|close|status> : ouvre ou ferme l'acces a la dimension End. */
public final class EndCommand implements CommandExecutor, TabCompleter {

    private static final List<String> OPTIONS = List.of("open", "close", "status");

    private final ChurosSMP plugin;
    private final Teleports teleports;

    public EndCommand(ChurosSMP plugin, Teleports teleports) {
        this.plugin = plugin;
        this.teleports = teleports;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.end.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.msg().send(sender, "general.usage", "usage", "/end <open|close|status>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "open", "ouvrir", "on" -> {
                teleports.setEndOpen(true);
                plugin.msg().broadcast("homes.end.opened");
            }
            case "close", "fermer", "off" -> {
                teleports.setEndOpen(false);
                plugin.msg().broadcast("homes.end.closed");
            }
            case "status", "etat" -> plugin.msg().send(sender, "homes.end.status",
                    "state", teleports.endOpen() ? "ouvert" : "ferme");
            default -> plugin.msg().send(sender, "general.usage", "usage", "/end <open|close|status>");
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
        for (String option : OPTIONS) {
            if (option.startsWith(prefix)) {
                out.add(option);
            }
        }
        return out;
    }
}
