package com.nthcore.shop.command;

import com.nthcore.NTHCore;
import com.nthcore.shop.ShopModule;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

/** /shop [categorie] */
public final class ShopCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final ShopModule shop;

    public ShopCommand(NTHCore plugin, ShopModule shop) {
        this.plugin = plugin;
        this.shop = shop;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.shop.use")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length > 0) {
            shop.openCategory(player, args[0].toLowerCase(Locale.ROOT));
        } else {
            shop.openMain(player);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return shop.prices().categories().stream().filter(id -> id.startsWith(prefix)).toList();
        }
        return List.of();
    }
}
