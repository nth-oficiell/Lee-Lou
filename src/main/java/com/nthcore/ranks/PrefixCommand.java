package com.nthcore.ranks;

import com.nthcore.NTHCore;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /prefix : consulter, definir ou retirer un prefixe. */
public final class PrefixCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final Prefixes prefixes;

    public PrefixCommand(NTHCore plugin, Prefixes prefixes) {
        this.plugin = plugin;
        this.prefixes = prefixes;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.msg().send(sender, "general.players-only");
                return true;
            }
            show(player);
            return true;
        }

        // /prefix <joueur> <texte|reset> : reserve aux administrateurs.
        if (args.length >= 2) {
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target != null) {
                if (!sender.hasPermission("nthcore.prefix.admin")) {
                    plugin.msg().send(sender, "general.no-permission");
                    return true;
                }
                apply(sender, target, join(args, 1), true);
                return true;
            }
        }

        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.prefix")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        apply(sender, player, String.join(" ", args), false);
        return true;
    }

    private void show(Player player) {
        String value = prefixes.colored(player.getUniqueId());
        plugin.msg().send(player, "rankprefix.current",
                "prefix", value.isEmpty() ? "&7aucun" : value);
    }

    private void apply(CommandSender sender, Player target, String input, boolean admin) {
        String value = Prefixes.clean(input);
        if (value.equalsIgnoreCase("reset")) {
            prefixes.reset(target.getUniqueId());
            if (admin) {
                plugin.msg().send(sender, "rankprefix.admin-set",
                        "player", target.getName(), "prefix", "&7aucun");
            } else {
                plugin.msg().send(sender, "rankprefix.reset");
            }
            return;
        }
        if (value.isEmpty() || Text.plain(value).isBlank()) {
            plugin.msg().send(sender, "rankprefix.invalid");
            return;
        }
        if (Prefixes.visibleLength(value) > Prefixes.MAX_VISIBLE) {
            plugin.msg().send(sender, "rankprefix.too-long", "max", Prefixes.MAX_VISIBLE);
            return;
        }
        prefixes.set(target.getUniqueId(), value);
        if (admin) {
            plugin.msg().send(sender, "rankprefix.admin-set",
                    "player", target.getName(), "prefix", Text.color(value));
        } else {
            plugin.msg().send(sender, "rankprefix.set", "prefix", Text.color(value));
        }
    }

    private String join(String[] args, int start) {
        StringBuilder builder = new StringBuilder();
        for (int index = start; index < args.length; index++) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(args[index]);
        }
        return builder.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            if ("reset".startsWith(prefix)) {
                out.add("reset");
            }
            if (sender.hasPermission("nthcore.prefix.admin")) {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(online.getName());
                    }
                }
            }
            return out;
        }
        if (args.length == 2 && sender.hasPermission("nthcore.prefix.admin")) {
            return List.of("reset");
        }
        return List.of();
    }

}
