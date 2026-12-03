package com.nthcore.profile.command;

import com.nthcore.NTHCore;
import com.nthcore.profile.ProfileModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /settings */
public final class SettingsCommand implements CommandExecutor {

    private final NTHCore plugin;
    private final ProfileModule module;

    public SettingsCommand(NTHCore plugin, ProfileModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.settings")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        module.openSettings(player);
        return true;
    }
}
