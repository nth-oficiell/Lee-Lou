package com.nthcore.profile.command;

import com.nthcore.NTHCore;
import com.nthcore.profile.ProfileModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /tags [reset] */
public final class TagsCommand implements CommandExecutor {

    private final NTHCore plugin;
    private final ProfileModule module;

    public TagsCommand(NTHCore plugin, ProfileModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.tags")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("reset")) {
            var account = plugin.accounts().get(player.getUniqueId());
            account.tag = null;
            plugin.accounts().markDirty(account);
            module.applyDisplay(player);
            plugin.msg().send(player, "profile.tags.none");
            return true;
        }
        module.openTags(player);
        return true;
    }
}
