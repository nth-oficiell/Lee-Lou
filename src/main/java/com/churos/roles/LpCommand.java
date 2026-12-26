package com.churos.roles;

import com.churos.ChurosSMP;
import com.churos.core.Fx;
import com.churos.core.Players;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** /lp : commandes rapides facon LuckPerms (user / group / list). */
public final class LpCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final RolesModule module;

    public LpCommand(ChurosSMP plugin, RolesModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.roles.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "user", "users", "joueur" -> user(sender, args);
            case "group", "groups", "groupe" -> group(sender, args);
            case "list", "liste" -> list(sender);
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender sender) {
        plugin.msg().sendRaw(sender, "&8— &b&lLuckPerms (CHUROS SMP) &8—");
        plugin.msg().sendRaw(sender, "&f/lp user <joueur> parent add|remove|set <role> [duree]");
        plugin.msg().sendRaw(sender, "&f/lp user <joueur> info");
        plugin.msg().sendRaw(sender, "&f/lp user <joueur> permission check <perm>");
        plugin.msg().sendRaw(sender, "&f/lp group <role> permission set|unset <perm>");
        plugin.msg().sendRaw(sender, "&f/lp group <role> prefix set <prefixe>");
        plugin.msg().sendRaw(sender, "&f/lp group <role> inherit add|remove <parent>");
        plugin.msg().sendRaw(sender, "&f/lp group <role> weight set <nombre>");
        plugin.msg().sendRaw(sender, "&f/lp group <role> default true|false");
        plugin.msg().sendRaw(sender, "&f/lp group <role> create [prefixe] &8| &fdelete");
        plugin.msg().sendRaw(sender, "&f/lp list");
    }

    private void user(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/lp user <joueur> <parent|info|permission> ...");
            return;
        }
        UUID target = Players.find(plugin, args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return;
        }
        String name = Players.name(plugin, target);
        String action = args[2].toLowerCase(Locale.ROOT);
        if (action.equals("info")) {
            RolesModule.RoleDef primary = module.primaryRole(target);
            plugin.msg().sendRaw(sender, "&8— &bRoles de &f" + name + " &8—");
            plugin.msg().sendRaw(sender, "&7Principal : "
                    + (primary == null ? "&7aucun" : Text.color(primary.prefix()) + " &8(&f" + primary.id() + "&8)"));
            plugin.msg().sendRaw(sender, "&7Effectifs : &f" + String.join(", ", module.effectiveRoles(target)));
            plugin.msg().sendRaw(sender, "&7Attribues : &f" + (module.assigned(target).isEmpty()
                    ? "aucun" : String.join(", ", module.assigned(target))));
            return;
        }
        if (action.equals("permission") || action.equals("perm")) {
            if (args.length < 5 || !args[3].equalsIgnoreCase("check")) {
                plugin.msg().send(sender, "general.usage", "usage",
                        "/lp user <joueur> permission check <permission>");
                return;
            }
            boolean found = false;
            for (String role : module.effectiveRoles(target)) {
                RolesModule.RoleDef def = module.definition(role);
                if (def != null && def.permissions().contains(args[4])) {
                    found = true;
                    break;
                }
            }
            plugin.msg().send(sender, found ? "roles.check-yes" : "roles.check-no",
                    "player", name, "permission", args[4]);
            return;
        }
        if (!action.equals("parent")) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/lp user <joueur> parent <add|remove|set> <role> [duree]");
            return;
        }
        if (args.length < 5) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/lp user <joueur> parent <add|remove|set> <role> [duree]");
            return;
        }
        String mode = args[3].toLowerCase(Locale.ROOT);
        RolesModule.RoleDef def = module.definition(args[4]);
        if (def == null) {
            plugin.msg().send(sender, "roles.not-found", "role", args[4]);
            return;
        }
        switch (mode) {
            case "add" -> {
                long duration = 0L;
                if (args.length >= 6) {
                    try {
                        duration = Text.parseDuration(args[5]);
                    } catch (IllegalArgumentException e) {
                        plugin.msg().send(sender, "general.usage", "usage",
                                "/lp user <joueur> parent add <role> [duree]");
                        return;
                    }
                }
                module.addRole(target, def.id(), duration);
                if (duration > 0) {
                    plugin.msg().send(sender, "roles.temp-set", "player", name, "role", def.id(),
                            "time", Text.duration(duration));
                } else {
                    plugin.msg().send(sender, "roles.added", "player", name, "role", def.id());
                }
            }
            case "remove", "del" -> {
                module.removeRole(target, def.id());
                plugin.msg().send(sender, "roles.removed", "player", name, "role", def.id());
            }
            case "set" -> {
                module.setRoles(target, List.of(def.id()));
                plugin.msg().send(sender, "roles.set", "player", name, "role", def.id());
            }
            default -> plugin.msg().send(sender, "general.usage", "usage",
                    "/lp user <joueur> parent <add|remove|set> <role> [duree]");
        }
        Fx.success(sender instanceof Player player ? player : null);
    }

    private void group(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage", "/lp group <role> <create|delete|permission|prefix|inherit|weight|default> ...");
            return;
        }
        String role = args[1].toLowerCase(Locale.ROOT);
        String action = args[2].toLowerCase(Locale.ROOT);
        if (action.equals("create")) {
            String prefix = args.length >= 4 ? join(args, 3) : "&7" + role;
            if (module.createRole(role, prefix)) {
                plugin.msg().send(sender, "roles.created", "role", role);
            } else {
                plugin.msg().send(sender, "roles.already", "role", role);
            }
            return;
        }
        if (module.definition(role) == null) {
            plugin.msg().send(sender, "roles.not-found", "role", role);
            return;
        }
        switch (action) {
            case "delete" -> {
                module.deleteRole(role);
                plugin.msg().send(sender, "roles.deleted", "role", role);
            }
            case "permission", "perm" -> {
                if (args.length < 5) {
                    plugin.msg().send(sender, "general.usage", "usage",
                            "/lp group <role> permission <set|unset> <permission>");
                    return;
                }
                boolean add = args[3].equalsIgnoreCase("set") || args[3].equalsIgnoreCase("add");
                module.editList(role, "permissions", args[4], add);
                plugin.msg().send(sender, "roles.edited", "role", role, "value", args[4]);
            }
            case "prefix", "prefixe" -> {
                if (args.length < 5 || !args[3].equalsIgnoreCase("set")) {
                    plugin.msg().send(sender, "general.usage", "usage", "/lp group <role> prefix set <prefixe>");
                    return;
                }
                String prefix = join(args, 4);
                module.setPrefix(role, prefix);
                plugin.msg().send(sender, "roles.prefix-set", "role", role, "prefix", Text.color(prefix));
            }
            case "inherit", "heritage" -> {
                if (args.length < 5) {
                    plugin.msg().send(sender, "general.usage", "usage",
                            "/lp group <role> inherit <add|remove> <parent>");
                    return;
                }
                boolean add = args[3].equalsIgnoreCase("add") || args[3].equalsIgnoreCase("set");
                module.editList(role, "inherit", args[4].toLowerCase(Locale.ROOT), add);
                plugin.msg().send(sender, "roles.edited", "role", role, "value", args[4]);
            }
            case "weight", "poids" -> {
                if (args.length < 5 || !args[3].equalsIgnoreCase("set")) {
                    plugin.msg().send(sender, "general.usage", "usage", "/lp group <role> weight set <nombre>");
                    return;
                }
                try {
                    int weight = Integer.parseInt(args[4]);
                    module.setWeight(role, weight);
                    plugin.msg().send(sender, "roles.edited", "role", role, "value", weight);
                } catch (NumberFormatException e) {
                    plugin.msg().send(sender, "general.invalid-number");
                }
            }
            case "default", "defaut" -> {
                if (args.length < 4) {
                    plugin.msg().send(sender, "general.usage", "usage", "/lp group <role> default <true|false>");
                    return;
                }
                boolean value = Boolean.parseBoolean(args[3]);
                module.setDefaultRole(role, value);
                plugin.msg().send(sender, "roles.edited", "role", role, "value", value ? "defaut" : "non-defaut");
            }
            default -> plugin.msg().send(sender, "general.usage", "usage",
                    "/lp group <role> <create|delete|permission|prefix|inherit|weight|default> ...");
        }
    }

    private void list(CommandSender sender) {
        plugin.msg().sendRaw(sender, "&8— &b&lRoles &8—");
        for (RolesModule.RoleDef def : module.definitions().values()) {
            plugin.msg().sendRaw(sender, "&8• " + Text.color(def.prefix()) + " &8(&f" + def.id()
                    + "&8) &7poids &f" + def.weight()
                    + (def.defaultRole() ? " &8| &adefaut" : "")
                    + " &8| &7perms &f" + def.permissions().size());
        }
    }

    private String join(String[] args, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(args[i]);
        }
        return sb.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("churos.roles.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("user", "group", "list"), args[0]);
        }
        if (args[0].equalsIgnoreCase("user")) {
            if (args.length == 2) {
                return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
            }
            if (args.length == 3) {
                return filter(List.of("parent", "info", "permission"), args[2]);
            }
            if (args.length == 4 && args[2].equalsIgnoreCase("parent")) {
                return filter(List.of("add", "remove", "set"), args[3]);
            }
            if (args.length == 5 && args[2].equalsIgnoreCase("parent")) {
                return filter(new ArrayList<>(module.definitions().keySet()), args[4]);
            }
            if (args.length == 4 && (args[2].equalsIgnoreCase("permission") || args[2].equalsIgnoreCase("perm"))) {
                return filter(List.of("check"), args[3]);
            }
            if (args.length == 5 && (args[2].equalsIgnoreCase("permission") || args[2].equalsIgnoreCase("perm"))
                    && args[3].equalsIgnoreCase("check")) {
                return filter(PermissionCatalog.all(plugin), args[4]);
            }
            if (args.length == 6 && args[2].equalsIgnoreCase("parent")
                    && args[3].equalsIgnoreCase("add")) {
                return filter(PermissionCatalog.DURATIONS, args[5]);
            }
        }
        if (args[0].equalsIgnoreCase("group")) {
            if (args.length == 2) {
                return filter(new ArrayList<>(module.definitions().keySet()), args[1]);
            }
            if (args.length == 3) {
                return filter(List.of("create", "delete", "permission", "prefix", "inherit", "weight", "default"), args[2]);
            }
            if (args.length == 4) {
                String action = args[2].toLowerCase(Locale.ROOT);
                if (action.equals("permission") || action.equals("perm")) {
                    return filter(List.of("set", "unset"), args[3]);
                }
                if (action.equals("prefix") || action.equals("weight")) {
                    return filter(List.of("set"), args[3]);
                }
                if (action.equals("inherit") || action.equals("heritage")) {
                    return filter(List.of("add", "remove"), args[3]);
                }
                if (action.equals("default")) {
                    return filter(List.of("true", "false"), args[3]);
                }
            }
            if (args.length == 5) {
                String action = args[2].toLowerCase(Locale.ROOT);
                boolean add = args[3].equalsIgnoreCase("set") || args[3].equalsIgnoreCase("add");
                if (action.equals("permission") || action.equals("perm")) {
                    return add
                            ? filter(PermissionCatalog.all(plugin), args[4])
                            : filter(PermissionCatalog.forRole(module, args[1].toLowerCase(Locale.ROOT)), args[4]);
                }
                if (action.equals("inherit") || action.equals("heritage")) {
                    return filter(PermissionCatalog.inheritChoices(module, args[1].toLowerCase(Locale.ROOT), add), args[4]);
                }
            }
        }
        return List.of();
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(value);
            }
        }
        return out;
    }
}
