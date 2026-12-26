package com.churos.profile.command;

import com.churos.ChurosSMP;
import com.churos.profile.ThemeGui;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

/** /theme [bleu|rouge|or|violet] : change le theme de couleur de l'interface. */
public final class ThemeCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public ThemeCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.settings")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            new ThemeGui(plugin, player).open();
            return true;
        }
        String id = args[0].toLowerCase(Locale.ROOT);
        if (!ThemeGui.valid(id)) {
            plugin.msg().send(player, "general.usage", "usage", "/theme <bleu|rouge|or|violet>");
            return true;
        }
        plugin.prefs().set(player.getUniqueId(), "theme", id);
        plugin.msg().send(player, "profile.theme.set", "theme", ThemeGui.labelFor(id));
        return true;
    }
}
