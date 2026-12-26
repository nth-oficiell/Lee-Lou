package com.churos.moderation;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

/** /antispam [on|off|status] : active ou desactive le filtre anti-spam. */
public final class AntispamCommand implements CommandExecutor {

    private final ChurosSMP plugin;

    public AntispamCommand(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.antispam.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "on", "activer", "enable" -> set(sender, true);
            case "off", "desactiver", "disable" -> set(sender, false);
            case "status", "info" -> status(sender);
            default -> plugin.msg().send(sender, "general.usage", "usage", "/antispam <on|off|status>");
        }
        return true;
    }

    private void set(CommandSender sender, boolean enabled) {
        plugin.cfg().main().raw().set("antispam.enabled", enabled);
        plugin.cfg().main().save();
        plugin.msg().send(sender, enabled ? "antispam.enabled" : "antispam.disabled");
        if (sender instanceof Player player) {
            Fx.success(player);
        }
    }

    private void status(CommandSender sender) {
        boolean enabled = plugin.cfg().main().bool("antispam.enabled", true);
        plugin.msg().send(sender, "antispam.status", "state",
                enabled ? plugin.msg().text("general.enabled") : plugin.msg().text("general.disabled"));
    }
}
