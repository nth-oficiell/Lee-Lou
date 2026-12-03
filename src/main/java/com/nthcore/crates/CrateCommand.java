package com.nthcore.crates;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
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

/** /crate : ouvrir, voir ses cles, lister les caisses et donner des cles. */
public final class CrateCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("keys", "list", "give", "help");

    private final NTHCore plugin;
    private final CrateService service;

    public CrateCommand(NTHCore plugin, CrateService service) {
        this.plugin = plugin;
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                plugin.msg().send(sender, "general.players-only");
                return true;
            }
            if (!player.hasPermission("nthcore.crate.use")) {
                plugin.msg().send(player, "general.no-permission");
                return true;
            }
            service.openGui(player);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "keys" -> keys(sender);
            case "list" -> list(sender);
            case "give" -> give(sender, args);
            case "help" -> help(sender);
            default -> plugin.msg().send(sender, "general.usage",
                    "usage", "/crate [keys|list|give <joueur> <caisse> [quantité]]");
        }
        return true;
    }

    private void keys(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!player.hasPermission("nthcore.crate.use")) {
            plugin.msg().send(player, "general.no-permission");
            return;
        }
        plugin.msg().send(player, "crate.keys-header");
        boolean any = false;
        for (Crate crate : service.crates()) {
            int count = service.keys(player, crate);
            if (count <= 0) {
                continue;
            }
            any = true;
            plugin.msg().send(player, "crate.keys-entry",
                    "crate", Text.plain(crate.name()), "count", count);
        }
        if (!any) {
            plugin.msg().send(player, "crate.keys-empty");
        }
    }

    private void list(CommandSender sender) {
        if (!sender.hasPermission("nthcore.crate.use") && !sender.hasPermission("nthcore.crate.admin")
                && !(sender instanceof org.bukkit.command.ConsoleCommandSender)) {
            plugin.msg().send(sender, "general.no-permission");
            return;
        }
        plugin.msg().send(sender, "crate.list-header");
        for (Crate crate : service.crates()) {
            plugin.msg().send(sender, "crate.list-entry",
                    "crate", Text.plain(crate.name()), "amount", crate.rewards().size());
        }
    }

    private void give(CommandSender sender, String[] args) {
        if (!sender.hasPermission("nthcore.crate.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return;
        }
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage",
                    "usage", "/crate give <joueur> <caisse> [quantité]");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.target-offline");
            return;
        }
        Crate crate = service.crate(args[2]);
        if (crate == null) {
            plugin.msg().send(sender, "crate.unknown", "crate", args[2]);
            return;
        }
        int amount = 1;
        if (args.length > 3) {
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException e) {
                plugin.msg().send(sender, "general.usage",
                        "usage", "/crate give <joueur> <caisse> [quantité]");
                return;
            }
        }
        if (amount <= 0 || amount > 2304) {
            plugin.msg().send(sender, "general.usage",
                    "usage", "/crate give <joueur> <caisse> [1-2304]");
            return;
        }
        service.giveKeys(target, crate, amount);
        plugin.msg().send(sender, "crate.given",
                "player", target.getName(), "crate", Text.plain(crate.name()), "amount", amount);
        Fx.success(target);
    }

    private void help(CommandSender sender) {
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&b&lCaisses");
        plugin.msg().sendRaw(sender, "&f/crate &8- &7ouvrir le menu des caisses");
        plugin.msg().sendRaw(sender, "&f/crate keys &8- &7voir tes clés");
        plugin.msg().sendRaw(sender, "&f/crate list &8- &7lister les caisses");
        plugin.msg().sendRaw(sender, "&f/crate give <joueur> <caisse> [n] &8- &7donner des clés");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream().filter(sub -> sub.startsWith(prefix)).toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            String prefix = args[2].toLowerCase(Locale.ROOT);
            List<String> ids = new ArrayList<>();
            for (Crate crate : service.crates()) {
                if (crate.id().startsWith(prefix)) {
                    ids.add(crate.id());
                }
            }
            return ids;
        }
        return List.of();
    }
}
