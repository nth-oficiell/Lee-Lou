package com.churos.kits;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /kit-apercu <kit> : affiche le kit porte sur un mannequin. */
public final class KitMannequinCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final KitService service;

    public KitMannequinCommand(ChurosSMP plugin, KitService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("churos.kit.use")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length < 1) {
            plugin.msg().send(player, "general.usage", "usage", "/kit-apercu <kit>");
            return true;
        }
        KitDef kit = service.kit(args[0]);
        if (kit == null) {
            plugin.msg().send(player, "kits.not-found");
            return true;
        }
        if (!service.showMannequin(player, kit)) {
            plugin.msg().send(player, "kits.mannequin-failed");
            return true;
        }
        plugin.msg().send(player, "kits.mannequin-shown", "kit", com.churos.core.Text.plain(kit.name()));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> ids = new ArrayList<>();
        for (KitDef kit : service.all()) {
            if (kit.id().startsWith(prefix)) {
                ids.add(kit.id());
            }
        }
        return ids;
    }
}
