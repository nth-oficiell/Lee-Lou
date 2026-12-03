package com.nthcore.auction.command;

import com.nthcore.NTHCore;
import com.nthcore.auction.AuctionModule;
import com.nthcore.core.Text;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /ah [vendre <prix> [jours]|mes|historique|rechercher] */
public final class AuctionCommand implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final AuctionModule module;

    public AuctionCommand(NTHCore plugin, AuctionModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.ah.use")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            module.open(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "vendre", "sell" -> {
                if (!player.hasPermission("nthcore.ah.sell")) {
                    plugin.msg().send(player, "general.no-permission");
                    return true;
                }
                if (args.length >= 2) {
                    long price;
                    try {
                        price = Text.parseMoney(args[1]);
                    } catch (NumberFormatException e) {
                        plugin.msg().send(player, "economy.invalid-amount");
                        return true;
                    }
                    int days = (int) module.defaultDurationDays();
                    if (args.length >= 3) {
                        try {
                            days = Integer.parseInt(args[2]);
                        } catch (NumberFormatException e) {
                            plugin.msg().send(player, "general.invalid-number");
                            return true;
                        }
                    }
                    module.createFromHand(player, price, days);
                } else {
                    plugin.input().ask(player, plugin.msg().raw("ah.price-prompt"), input -> {
                        long price;
                        try {
                            price = Text.parseMoney(input);
                        } catch (NumberFormatException e) {
                            plugin.msg().send(player, "economy.invalid-amount");
                            return;
                        }
                        List<Integer> durations = module.durations();
                        plugin.input().ask(player, "Durée en jours ? " + durations, durationInput -> {
                            int days;
                            try {
                                days = Integer.parseInt(durationInput.trim().replace("j", ""));
                            } catch (NumberFormatException e) {
                                plugin.msg().send(player, "general.invalid-number");
                                return;
                            }
                            module.createFromHand(player, price, days);
                        });
                    });
                }
            }
            case "mes", "mine", "own" -> module.openOwn(player);
            case "historique", "history" -> module.openHistory(player);
            case "rechercher", "search" -> {
                if (args.length >= 2) {
                    module.openSearch(player, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                } else {
                    plugin.input().ask(player, plugin.msg().raw("ah.search.prompt"), input ->
                            module.openSearch(player, input));
                }
            }
            default -> plugin.msg().send(player, "general.usage",
                    "usage", "/ah [vendre <prix> [jours]|mes|historique|rechercher]");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String option : List.of("vendre", "mes", "historique", "rechercher")) {
                if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(option);
                }
            }
            return out;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("vendre")) {
            return module.durations().stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
