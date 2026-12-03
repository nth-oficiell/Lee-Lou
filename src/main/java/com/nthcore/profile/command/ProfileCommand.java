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
import java.util.UUID;

/** /profile, /stats, /playtime, /level */
public final class ProfileCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final ProfileModule module;

    public ProfileCommand(NTHCore plugin, ProfileModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(java.util.Locale.ROOT);
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        String permission = switch (name) {
            case "stats" -> "nthcore.stats";
            case "playtime" -> "nthcore.playtime";
            case "level" -> "nthcore.level";
            default -> "nthcore.profile";
        };
        if (!player.hasPermission(permission)) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        UUID target = player.getUniqueId();
        if (args.length > 0) {
            UUID resolved = Players.find(plugin, args[0]);
            if (resolved == null) {
                plugin.msg().send(player, "general.player-not-found", "player", args[0]);
                return true;
            }
            target = resolved;
        }
        switch (name) {
            case "stats" -> module.openStats(player, target);
            case "playtime" -> plugin.msg().send(player, "profile.playtime",
                    "player", module.resolvedName(target),
                    "time", Text.duration(module.playtime(target) * 1000L));
            case "level" -> sendLevel(player, target);
            default -> module.openProfile(player, target);
        }
        return true;
    }

    private void sendLevel(Player player, UUID target) {
        Account account = plugin.accounts().get(target);
        long inLevel = plugin.economy().xpInCurrentLevel(account);
        long needed = plugin.economy().xpRequiredForNextLevel(account);
        double ratio = needed <= 0 ? 0D : (double) inLevel / (double) needed;
        plugin.msg().send(player, "profile.level.info",
                "level", account.level,
                "xp", Text.number(inLevel),
                "needed", Text.number(needed),
                "bar", Text.bar(ratio, 20, "&b", "&8"));
        if (!target.equals(player.getUniqueId())) {
            plugin.msg().sendRaw(player, "&7Joueur : &f" + module.resolvedName(target));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(args[0].toLowerCase()))
                    .toList();
        }
        return List.of();
    }
}
