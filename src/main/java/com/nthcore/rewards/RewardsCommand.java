package com.nthcore.rewards;

import com.nthcore.NTHCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /daily, /calendrier [test <jour|off>], /rewards. */
public final class RewardsCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final RewardsModule module;

    public RewardsCommand(NTHCore plugin, RewardsModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "daily" -> {
                if (!player.hasPermission("nthcore.daily")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                module.openDaily(player);
            }
            case "calendrier", "calendar", "advent" -> {
                if (args.length > 0 && args[0].equalsIgnoreCase("test")) {
                    handleTest(player, args);
                    return true;
                }
                if (!player.hasPermission("nthcore.calendar")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                module.openCalendar(player);
            }
            case "rewards", "recompenses" -> {
                if (!player.hasPermission("nthcore.rewards")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                module.openMenu(player);
            }
            default -> plugin.msg().send(player, "general.unknown-command");
        }
        return true;
    }

    private void handleTest(Player player, String[] args) {
        if (!player.hasPermission("nthcore.calendar.test")) {
            plugin.msg().send(player, "calendar.test.no-permission");
            return;
        }
        if (args.length < 2) {
            plugin.msg().sendRaw(player, plugin.msg().raw("calendar.test.usage"));
            return;
        }
        String value = args[1].toLowerCase(Locale.ROOT);
        if (value.equals("off") || value.equals("desactiver") || value.equals("désactiver")) {
            module.calendar().setTest(false, 0);
            plugin.msg().send(player, "calendar.test.disabled");
            return;
        }
        try {
            int day = Integer.parseInt(value);
            if (day < 1 || day > 24) {
                throw new NumberFormatException("jour hors limites");
            }
            module.calendar().setTest(true, day);
            plugin.msg().send(player, "calendar.test.enabled", "day", day);
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof com.nthcore.gui.Gui) {
                player.closeInventory();
            }
            module.openCalendar(player);
        } catch (NumberFormatException e) {
            plugin.msg().sendRaw(player, plugin.msg().raw("calendar.test.usage"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("calendrier")) {
            return List.of();
        }
        if (!sender.hasPermission("nthcore.calendar.test")) {
            return List.of();
        }
        if (args.length == 1) {
            return List.of("test");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("test")) {
            List<String> out = new ArrayList<>();
            out.add("off");
            for (int day = 1; day <= 24; day++) {
                out.add(String.valueOf(day));
            }
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return out.stream().filter(value -> value.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
