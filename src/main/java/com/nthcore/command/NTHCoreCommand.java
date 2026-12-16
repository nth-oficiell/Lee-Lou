package com.nthcore.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /nthcore <reload|modules|version> */
public final class NTHCoreCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;

    public NTHCoreCommand(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            plugin.msg().sendRaw(sender, "&8&m----------------&r &b&lNTHCore &8&m----------------");
            plugin.msg().sendRaw(sender, "&7Version : &f" + plugin.getPluginMeta().getVersion()
                    + " &8| &7API : &f" + plugin.getPluginMeta().getAPIVersion());
            plugin.msg().sendRaw(sender, "&7Modules : &f" + plugin.modules().ids().size());
            plugin.msg().sendRaw(sender, "&7Base : &f" + (plugin.db().mysql() ? "MySQL/MariaDB" : "SQLite"));
            plugin.msg().sendRaw(sender, "&7Commandes : &f/nthcore reload &8| &f/nthcore modules &8| &f/nthcore menu");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                if (!sender.hasPermission("nthcore.reload")) {
                    plugin.msg().send(sender, "general.no-permission");
                    return true;
                }
                long start = System.currentTimeMillis();
                boolean ok = plugin.reloadAll();
                if (ok) {
                    plugin.msg().send(sender, "general.reloaded", "time", System.currentTimeMillis() - start);
                } else {
                    plugin.msg().send(sender, "general.reload-failed");
                }
            }
            case "modules", "module" -> {
                if (!sender.hasPermission("nthcore.admin")) {
                    plugin.msg().send(sender, "general.no-permission");
                    return true;
                }
                plugin.msg().sendRaw(sender, "&8— &bModules NTHCore &8—");
                for (Module module : plugin.modules().all()) {
                    plugin.msg().sendRaw(sender, "&8• &f" + module.id() + " &8- &a" + module.status());
                }
            }
            case "menu", "admin" -> {
                if (!sender.hasPermission("nthcore.admin")) {
                    plugin.msg().send(sender, "general.no-permission");
                    return true;
                }
                if (!(sender instanceof org.bukkit.entity.Player player)) {
                    plugin.msg().send(sender, "general.players-only");
                    return true;
                }
                new AdminMenuGui(plugin, player).open();
            }
            case "version" -> plugin.msg().sendRaw(sender, "&bNTHCore &f" + plugin.getPluginMeta().getVersion()
                    + " &7(Paper " + plugin.getPluginMeta().getAPIVersion() + ")");
            default -> plugin.msg().send(sender, "general.usage", "usage", "/nthcore <reload|modules|menu|version>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String option : List.of("reload", "modules", "menu", "version")) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(option);
                }
            }
            return out;
        }
        return List.of();
    }
}
