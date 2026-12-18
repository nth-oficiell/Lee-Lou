package com.nthcore.kits;

import com.nthcore.NTHCore;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /kit [nom] */
public final class KitCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final KitService service;

    public KitCommand(NTHCore plugin, KitService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("edit")) {
            if (!player.hasPermission("nthcore.kit.admin")) {
                plugin.msg().send(player, "general.no-permission");
                return true;
            }
            if (args.length < 2) {
                plugin.msg().send(player, "general.usage", "usage", "/kit edit <kit>");
                return true;
            }
            KitDef target = service.kit(args[1]);
            if (target == null) {
                plugin.msg().send(player, "kits.not-found");
                return true;
            }
            new KitEditGui(plugin, service, player, target).open();
            return true;
        }
        if (!player.hasPermission("nthcore.kit.use")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            new KitGui(plugin, service, player).open();
            return true;
        }
        KitDef kit = service.kit(args[0]);
        if (kit == null) {
            plugin.msg().send(player, "kits.not-found");
            return true;
        }
        new KitPreviewGui(plugin, service, player, kit).open();
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("edit") && sender.hasPermission("nthcore.kit.admin")) {
            List<String> ids = new ArrayList<>();
            for (KitDef kit : service.all()) {
                if (kit.id().startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    ids.add(kit.id());
                }
            }
            return ids;
        }
        if (args.length != 1) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        if (sender.hasPermission("nthcore.kit.admin") && "edit".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            ids.add("edit");
        }
        for (KitDef kit : service.all()) {
            if (kit.id().startsWith(args[0].toLowerCase(Locale.ROOT))) {
                ids.add(kit.id());
            }
        }
        return ids;
    }
}
