package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /bw : partie, configuration et administration BedWars. */
public final class BedWarsCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of(
            "join", "leave", "start", "stop", "info", "shop", "setup", "generate", "setlobby",
            "setspectator", "pos1", "pos2", "teamspawn", "teambed", "gen", "save");

    private final NTHCore plugin;
    private final BedWarsModule module;

    public BedWarsCommand(NTHCore plugin, BedWarsModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player player) {
                module.game().info(player);
            } else {
                module.game().info(sender);
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("info")) {
            module.game().info(sender);
            return true;
        }
        Player player = sender instanceof Player p ? p : null;
        if (player == null && !sub.equals("stop") && !sub.equals("generate")) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (player != null && !player.hasPermission("nthcore.bw") && !player.hasPermission("nthcore.bw.admin")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        boolean admin = player == null
                ? sender.hasPermission("nthcore.bw.admin")
                : player.hasPermission("nthcore.bw.admin");
        switch (sub) {
            case "generate" -> {
                if (!admin) {
                    plugin.msg().send(sender, "bw.admin-only");
                    return true;
                }
                module.generate(sender);
            }
            case "join" -> {
                if (!module.ensureArena(player)) {
                    return true;
                }
                module.game().join(player);
            }
            case "leave" -> module.game().leave(player);
            case "shop" -> module.game().shop(player);
            case "start" -> {
                if (!admin) {
                    plugin.msg().send(player, "bw.admin-only");
                    return true;
                }
                if (!module.ensureArena(player)) {
                    return true;
                }
                module.game().forceStart(player);
            }
            case "stop" -> {
                if (!admin) {
                    plugin.msg().send(player, "bw.admin-only");
                    return true;
                }
                module.game().stop(player);
            }
            case "setup" -> {
                if (!admin) {
                    plugin.msg().send(player, "bw.admin-only");
                    return true;
                }
                setupHelp(player);
            }
            case "setlobby" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                module.arena().lobby(player.getLocation());
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            case "setspectator" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                module.arena().spectator(player.getLocation());
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            case "pos1" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                module.arena().pos1(player.getLocation());
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            case "pos2" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                module.arena().pos2(player.getLocation());
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            case "teamspawn" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                TeamColor team = args.length > 1 ? TeamColor.parse(args[1]) : null;
                if (team == null) {
                    plugin.msg().send(player, "general.usage", "usage", "/bw teamspawn <RED|BLUE|GREEN|YELLOW>");
                    return true;
                }
                module.arena().spawn(team, player.getLocation());
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            case "teambed" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                TeamColor team = args.length > 1 ? TeamColor.parse(args[1]) : null;
                if (team == null) {
                    plugin.msg().send(player, "general.usage", "usage", "/bw teambed <RED|BLUE|GREEN|YELLOW>");
                    return true;
                }
                org.bukkit.block.Block target = player.getTargetBlockExact(6);
                org.bukkit.Location bedLocation = target != null && target.getType().name().endsWith("_BED")
                        ? target.getLocation() : player.getLocation();
                module.arena().bed(team, bedLocation);
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            case "gen" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                generator(player, args);
            }
            case "save" -> {
                if (!requireAdmin(player, admin)) {
                    return true;
                }
                List<String> missing = module.arena().missing();
                if (!missing.isEmpty()) {
                    plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cConfiguration incomplete : &f"
                            + String.join(", ", missing));
                    plugin.msg().send(player, "bw.setup-incomplete");
                    return true;
                }
                module.arena().save();
                plugin.msg().send(player, "bw.saved");
            }
            default -> plugin.msg().send(player, "general.unknown-command");
        }
        return true;
    }

    private boolean requireAdmin(Player player, boolean admin) {
        if (player == null) {
            plugin.msg().send(Bukkit.getConsoleSender(), "general.players-only");
            return false;
        }
        if (!admin) {
            plugin.msg().send(player, "bw.admin-only");
            return false;
        }
        return true;
    }

    private void generator(Player player, String[] args) {
        if (args.length < 3) {
            plugin.msg().send(player, "general.usage", "usage",
                    "/bw gen <RED|BLUE|GREEN|YELLOW|diamond|emerald> <iron|gold|diamond|emerald>");
            return;
        }
        String target = args[1].toUpperCase(Locale.ROOT);
        String resource = args[2].toUpperCase(Locale.ROOT);
        TeamColor team = TeamColor.parse(target);
        if (team != null) {
            Material material = resource.equals("IRON") ? Material.IRON_INGOT
                    : resource.equals("GOLD") ? Material.GOLD_INGOT : null;
            if (material == null) {
                plugin.msg().send(player, "general.usage", "usage", "/bw gen <equipe> <iron|gold>");
                return;
            }
            module.arena().teamGenerator(team, material, player.getLocation());
        } else if (target.equals("DIAMOND") || target.equals("EMERALD")) {
            Material material = Material.valueOf(target);
            if (!resource.equals(target)) {
                plugin.msg().send(player, "general.usage", "usage", "/bw gen diamond diamond");
                return;
            }
            module.arena().midGenerator(material, player.getLocation());
        } else {
            plugin.msg().send(player, "general.usage", "usage",
                    "/bw gen <RED|BLUE|GREEN|YELLOW|diamond|emerald> <iron|gold|diamond|emerald>");
            return;
        }
        module.arena().save();
        plugin.msg().send(player, "bw.saved");
    }

    private void setupHelp(Player player) {
        plugin.msg().sendRaw(player, plugin.msg().prefix() + "&e&lConfiguration BedWars");
        plugin.msg().sendRaw(player, "&f/bw generate &8- &7génère la map complète automatiquement");
        plugin.msg().sendRaw(player, "&f/bw setlobby &8- &7point de spawn du lobby");
        plugin.msg().sendRaw(player, "&f/bw setspectator &8- &7point des spectateurs");
        plugin.msg().sendRaw(player, "&f/bw pos1 &8/ &f/bw pos2 &8- &7coins de l'arene");
        plugin.msg().sendRaw(player, "&f/bw teamspawn <equipe> &8- &7spawn de l'equipe");
        plugin.msg().sendRaw(player, "&f/bw teambed <equipe> &8- &7lit de l'equipe (vise le lit)");
        plugin.msg().sendRaw(player, "&f/bw gen <equipe> <iron|gold> &8- &7generateur d'equipe");
        plugin.msg().sendRaw(player, "&f/bw gen diamond diamond &8- &7generateur central");
        plugin.msg().sendRaw(player, "&f/bw save &8- &7valider et sauvegarder");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix)) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("teamspawn") || args[0].equalsIgnoreCase("teambed"))) {
            return List.of("RED", "BLUE", "GREEN", "YELLOW");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("gen")) {
            return List.of("RED", "BLUE", "GREEN", "YELLOW", "diamond", "emerald");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("gen")) {
            String target = args[1].toUpperCase(Locale.ROOT);
            return target.equals("DIAMOND") || target.equals("EMERALD")
                    ? List.of(target.toLowerCase(Locale.ROOT))
                    : List.of("iron", "gold");
        }
        return List.of();
    }
}
