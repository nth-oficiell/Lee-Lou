package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.bedwars.BedWarsStatsDao.Stats;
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
            "join", "leave", "start", "stop", "info", "setup", "generate",
            "spectate", "stats", "top", "classement", "vote", "setlobby", "setspectator", "pos1", "pos2", "teamspawn",
            "teambed", "gen", "save", "rapide", "fast", "4v4");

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
        if (player == null && !sub.equals("stop") && !sub.equals("generate")
                && !sub.equals("stats") && !sub.equals("top") && !sub.equals("classement")
                && !sub.equals("ranking") && !sub.equals("rank")) {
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
            case "spectate" -> {
                if (args.length < 2) {
                    plugin.msg().send(player, "general.usage", "usage", "/bw spectate <joueur>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    plugin.msg().send(player, "general.player-not-found", "player", args[1]);
                    return true;
                }
                module.game().spectate(player, target);
            }
            case "stats" -> stats(sender, player, args);
            case "top" -> top(sender);
            case "classement", "ranking", "rank" -> ranking(sender, player, args);
            case "vote" -> {
                if (args.length < 2) {
                    module.game().openVote(player);
                    return true;
                }
                try {
                    module.game().vote(player, Integer.parseInt(args[1]));
                } catch (NumberFormatException e) {
                    plugin.msg().send(player, "general.usage", "usage", "/bw vote <1|2>");
                }
            }
            case "rapide", "fast" -> {
                if (!admin) {
                    plugin.msg().send(player, "bw.admin-only");
                    return true;
                }
                if (module.game().isRunning()) {
                    plugin.msg().send(player, "bw.mode-busy");
                    return true;
                }
                Boolean value = parseToggle(args, module.game().isFastMode());
                if (value == null) {
                    plugin.msg().send(player, "general.usage", "usage", "/bw rapide [on|off]");
                    return true;
                }
                module.game().setFastMode(value);
                plugin.msg().send(player, value ? "bw.fast-enabled" : "bw.fast-disabled");
            }
            case "4v4" -> {
                if (!admin) {
                    plugin.msg().send(player, "bw.admin-only");
                    return true;
                }
                if (module.game().isRunning()) {
                    plugin.msg().send(player, "bw.mode-busy");
                    return true;
                }
                Boolean value = parseToggle(args, module.game().isFourVfour());
                if (value == null) {
                    plugin.msg().send(player, "general.usage", "usage", "/bw 4v4 [on|off]");
                    return true;
                }
                module.game().setFourVfour(value);
                plugin.msg().send(player, value ? "bw.4v4-enabled" : "bw.4v4-disabled");
            }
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

    private void stats(CommandSender sender, Player player, String[] args) {
        String name = args.length > 1 ? args[1] : (player == null ? null : player.getName());
        if (name == null || name.isBlank()) {
            plugin.msg().send(sender, "general.usage", "usage", "/bw stats [joueur]");
            return;
        }
        BedWarsStatsDao dao = new BedWarsStatsDao(plugin.db());
        java.util.UUID uuid = null;
        Player online = Bukkit.getPlayerExact(name);
        Stats known = dao.byName(name);
        if (online != null) {
            uuid = online.getUniqueId();
        } else if (known != null) {
            uuid = known.uuid();
        }
        Stats stats = uuid == null ? null : dao.get(uuid);
        if (stats == null) {
            plugin.msg().send(sender, "bw.stats-none", "player", name);
            return;
        }
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&e&lBedWars &8- &f" + stats.name());
        plugin.msg().sendRaw(sender, "&7Victoires : &a" + stats.wins()
                + " &8| &7Défaites : &c" + stats.losses()
                + " &8| &7Parties : &f" + stats.games());
        plugin.msg().sendRaw(sender, "&7Kills : &f" + stats.kills()
                + " &8| &7Morts : &f" + stats.deaths()
                + " &8| &7Lits cassés : &e" + stats.beds());
        plugin.msg().sendRaw(sender, "&7Taux de victoire : &a"
                + String.format(Locale.ROOT, "%.1f", stats.winRate()) + "%");
    }

    private void ranking(CommandSender sender, Player player, String[] args) {
        String raw = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "victoires";
        String category = switch (raw) {
            case "kills", "kill" -> "kills";
            case "lits", "lit", "beds", "bed" -> "beds";
            case "ratio", "kd", "kdr" -> "ratio";
            default -> "wins";
        };
        String label = switch (category) {
            case "kills" -> "kills";
            case "beds" -> "lits casses";
            case "ratio" -> "ratio K/M";
            default -> "victoires";
        };
        List<Stats> top = new BedWarsStatsDao(plugin.db()).topBy(category, 10);
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&e&lClassement BedWars &8- &7" + label);
        if (top.isEmpty()) {
            plugin.msg().sendRaw(sender, "&7Aucune partie enregistree pour le moment.");
            return;
        }
        int rank = 1;
        for (Stats stats : top) {
            String value = switch (category) {
                case "kills" -> stats.kills() + " kills";
                case "beds" -> stats.beds() + " lits";
                case "ratio" -> String.format(Locale.ROOT, "%.2f", stats.ratio())
                        + " &7(" + stats.kills() + "K/" + stats.deaths() + "M)";
                default -> stats.wins() + " victoires";
            };
            plugin.msg().sendRaw(sender, "&e#" + rank + " &f" + stats.name() + " &8- &a" + value);
            rank++;
        }
        plugin.msg().sendRaw(sender, "&7Categories : &fvictoires&7, &fkills&7, &flits&7, &fratio");
    }

    private void top(CommandSender sender) {
        List<Stats> top = new BedWarsStatsDao(plugin.db()).top(10);
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&e&lTop BedWars &8- &7victoires");
        if (top.isEmpty()) {
            plugin.msg().sendRaw(sender, "&7Aucune partie enregistrée pour le moment.");
            return;
        }
        int rank = 1;
        for (Stats stats : top) {
            plugin.msg().sendRaw(sender, "&e#" + rank + " &f" + stats.name()
                    + " &8- &a" + stats.wins() + " victoires &7(&f" + stats.kills()
                    + " kills, " + stats.beds() + " lits&7)");
            rank++;
        }
    }

    private Boolean parseToggle(String[] args, boolean current) {
        if (args.length < 2) {
            return !current;
        }
        String value = args[1].toLowerCase(Locale.ROOT);
        if (value.equals("on") || value.equals("actif") || value.equals("true") || value.equals("oui")) {
            return true;
        }
        if (value.equals("off") || value.equals("inactif") || value.equals("false") || value.equals("non")) {
            return false;
        }
        return null;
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
        plugin.msg().sendRaw(player, "&fVillageois &8- &7boutique (Marchand) et améliorations au lobby et aux bases");
        plugin.msg().sendRaw(player, "&f/bw stats [joueur] &8- &7statistiques BedWars");
        plugin.msg().sendRaw(player, "&f/bw vote [1|2] &8- &7ouvre le menu de vote des arènes");
        plugin.msg().sendRaw(player, "&f/bw rapide [on|off] &8- &7générateurs x2 et départ plus rapide");
        plugin.msg().sendRaw(player, "&f/bw 4v4 [on|off] &8- &7format deux équipes de quatre");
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
        if (args.length == 2 && args[0].equalsIgnoreCase("vote")) {
            return List.of("1", "2");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("rapide") || args[0].equalsIgnoreCase("fast")
                || args[0].equalsIgnoreCase("4v4"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return List.of("on", "off").stream().filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("classement") || args[0].equalsIgnoreCase("ranking")
                || args[0].equalsIgnoreCase("rank"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return List.of("victoires", "kills", "lits", "ratio").stream()
                    .filter(value -> value.startsWith(prefix)).toList();
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("spectate") || args[0].equalsIgnoreCase("stats"))) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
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
