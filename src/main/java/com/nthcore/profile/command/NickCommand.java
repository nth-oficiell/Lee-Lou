package com.nthcore.profile.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import com.nthcore.model.Account;
import com.nthcore.profile.ProfileModule;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** /nick <pseudo|reset> [joueur] */
public final class NickCommand implements CommandExecutor, TabCompleter {

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_]{3,16}");

    private final NTHCore plugin;
    private final ProfileModule module;

    public NickCommand(NTHCore plugin, ProfileModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.nick")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            plugin.msg().send(player, "general.usage", "usage", "/nick <pseudo|reset> [joueur]");
            return true;
        }
        UUID target = player.getUniqueId();
        if (args.length > 1) {
            if (!player.hasPermission("nthcore.nick.others")) {
                plugin.msg().send(player, "general.no-permission");
                return true;
            }
            UUID resolved = Players.find(plugin, args[1]);
            if (resolved == null) {
                plugin.msg().send(player, "general.player-not-found", "player", args[1]);
                return true;
            }
            target = resolved;
        }
        Account account = plugin.accounts().get(target);
        if (args[0].equalsIgnoreCase("reset")) {
            account.nick = null;
            plugin.accounts().markDirty(account);
            Player online = Bukkit.getPlayer(target);
            if (online != null) {
                module.applyDisplay(online);
            }
            plugin.msg().send(player, "profile.nick.reset");
            return true;
        }
        String requested = args[0];
        if (requested.length() > 16) {
            plugin.msg().send(player, "profile.nick.too-long");
            return true;
        }
        if (!VALID.matcher(requested).matches()) {
            plugin.msg().send(player, "profile.nick.invalid");
            return true;
        }
        account.nick = requested;
        plugin.accounts().markDirty(account);
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            module.applyDisplay(online);
        }
        plugin.msg().send(player, "profile.nick.set", "nick", requested);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("reset").stream().filter(value -> value.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .toList();
        }
        if (args.length == 2 && sender.hasPermission("nthcore.nick.others")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        }
        return List.of();
    }
}
