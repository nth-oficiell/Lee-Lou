package com.nthcore.profile.command;

import com.nthcore.NTHCore;
import com.nthcore.profile.SoundSettingsGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /sons-gui : personnaliser les sons de clic, d'erreur et de succes. */
public final class SoundSettingsCommand implements CommandExecutor {

    private final NTHCore plugin;

    public SoundSettingsCommand(NTHCore plugin) {
        this.plugin = plugin;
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
        new SoundSettingsGui(plugin, player).open();
        return true;
    }
}
