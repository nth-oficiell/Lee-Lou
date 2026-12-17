package com.nthcore.homes.command;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.homes.HomesModule;
import com.nthcore.homes.HomesService;
import com.nthcore.model.Home;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Regroupe /home, /sethome, /delhome, /homes, /spawn, /setspawn, /tpa, /tpahere, /tpaccept, /tpdeny et /rtp. */
public final class HomesCommands implements CommandExecutor, TabCompleter {

    private final NTHCore plugin;
    private final HomesModule module;

    public HomesCommands(NTHCore plugin, HomesModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (!(sender instanceof Player player) && !name.equals("homes")) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        Player target = sender instanceof Player p ? p : null;
        switch (name) {
            case "home" -> home(sender, target, args);
            case "homes" -> homes(sender, target);
            case "sethome" -> sethome(sender, target, args);
            case "delhome" -> delhome(sender, target, args);
            case "spawn" -> spawn(sender, target);
            case "setspawn" -> setspawn(sender, target);
            case "tpa" -> tpa(sender, target, args);
            case "tpahere" -> tpahere(sender, target, args);
            case "tpaccept" -> tpaccept(sender, target, args);
            case "tpdeny" -> tpdeny(sender, target, args);
            case "tpauto" -> tpauto(sender, target);
            case "rtp" -> rtp(sender, target, args);
            default -> plugin.msg().send(sender, "general.unknown-command");
        }
        return true;
    }

    private boolean permission(CommandSender sender, String node) {
        if (!sender.hasPermission(node)) {
            plugin.msg().send(sender, "general.no-permission");
            return false;
        }
        return true;
    }

    private void home(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.homes.use")) {
            return;
        }
        HomesService service = module.homes();
        List<Home> homes = service.homes(player.getUniqueId());
        if (homes.isEmpty()) {
            plugin.msg().send(player, "homes.no-homes");
            Fx.error(player);
            return;
        }
        if (args.length == 0) {
            if (homes.size() == 1) {
                module.teleportHome(player, homes.get(0));
            } else {
                module.openHomes(player);
            }
            return;
        }
        Home home = service.home(player.getUniqueId(), args[0]);
        if (home == null) {
            plugin.msg().send(player, "homes.not-found", "name", args[0]);
            Fx.error(player);
            return;
        }
        module.teleportHome(player, home);
    }

    private void homes(CommandSender sender, Player player) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.homes.use")) {
            return;
        }
        module.openHomes(player);
    }

    private void sethome(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.homes.use")) {
            return;
        }
        HomesService service = module.homes();
        String name = args.length > 0 ? args[0] : "home";
        if (!service.validName(name)) {
            if (name.length() > service.maxNameLength()) {
                plugin.msg().send(player, "homes.name-too-long", "max", service.maxNameLength());
            } else {
                plugin.msg().send(player, "homes.invalid-name");
            }
            Fx.error(player);
            return;
        }
        if (!service.sethome(player, name)) {
            int limit = service.limit(player);
            plugin.msg().send(player, "homes.limit", "limit", limit < 0 ? "∞" : String.valueOf(limit));
            Fx.error(player);
            return;
        }
        plugin.msg().send(player, "homes.set", "name", name);
        Fx.success(player);
    }

    private void delhome(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.homes.use")) {
            return;
        }
        if (args.length == 0) {
            plugin.msg().send(player, "general.usage", "usage", "/delhome <nom>");
            return;
        }
        if (module.homes().delete(player.getUniqueId(), args[0])) {
            plugin.msg().send(player, "homes.deleted", "name", args[0]);
            Fx.success(player);
        } else {
            plugin.msg().send(player, "homes.not-found", "name", args[0]);
            Fx.error(player);
        }
    }

    private void spawn(CommandSender sender, Player player) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.spawn")) {
            return;
        }
        com.nthcore.combat.CombatModule combat = plugin.modules() == null ? null
                : plugin.modules().get("combat", com.nthcore.combat.CombatModule.class);
        if (combat != null && combat.inCombat(player.getUniqueId())) {
            plugin.msg().send(player, "combat.spawn-blocked");
            Fx.error(player);
            return;
        }
        module.teleports().teleportSpawn(player);
    }

    private void setspawn(CommandSender sender, Player player) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.spawn.admin")) {
            return;
        }
        module.teleports().setSpawn(player);
    }

    private void tpa(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.tpa")) {
            return;
        }
        if (args.length == 0) {
            plugin.msg().send(player, "general.usage", "usage", "/tpa <joueur>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(player, "general.player-not-found", "player", args[0]);
            Fx.error(player);
            return;
        }
        module.tpa().send(player, target);
    }

    private void tpahere(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.tpa")) {
            return;
        }
        if (args.length == 0) {
            plugin.msg().send(player, "general.usage", "usage", "/tpahere <joueur>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            plugin.msg().send(player, "general.player-not-found", "player", args[0]);
            Fx.error(player);
            return;
        }
        module.tpa().sendHere(player, target);
    }

    private void tpaccept(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.tpa")) {
            return;
        }
        module.tpa().accept(player, args.length > 0 ? args[0] : null);
    }

    private void tpdeny(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.tpa")) {
            return;
        }
        module.tpa().deny(player, args.length > 0 ? args[0] : null);
    }

    private void tpauto(CommandSender sender, Player player) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.tpa")) {
            return;
        }
        boolean enabled = plugin.prefs().toggle(player.getUniqueId(), "tpauto", false);
        plugin.msg().send(player, enabled ? "homes.tpauto.enabled" : "homes.tpauto.disabled");
    }

    private void rtp(CommandSender sender, Player player, String[] args) {
        if (player == null) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        if (!permission(player, "nthcore.rtp")) {
            return;
        }
        module.teleports().rtp(player, args.length > 0 ? args[0] : null);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player player) || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        String name = command.getName().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        switch (name) {
            case "home", "delhome" -> {
                for (Home home : module.homes().homes(player.getUniqueId())) {
                    if (home.name().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(home.name());
                    }
                }
            }
            case "tpa", "tpahere" -> {
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (!online.equals(player) && online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(online.getName());
                    }
                }
            }
            case "tpaccept", "tpdeny" -> {
                for (String pending : module.tpa().pendingNames(player)) {
                    if (pending.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(pending);
                    }
                }
            }
            case "rtp" -> {
                for (String option : List.of("nether", "end")) {
                    if (option.startsWith(prefix)) {
                        out.add(option);
                    }
                }
                for (var world : Bukkit.getWorlds()) {
                    if (world.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(world.getName());
                    }
                }
            }
            default -> {
            }
        }
        return out;
    }
}
