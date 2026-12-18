package com.nthcore.roles;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Players;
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
import java.util.Set;
import java.util.UUID;

/** /role : gestion des roles facon LuckPerms (prefixe, permissions, heritage). */
public final class RolesCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of(
            "list", "info", "set", "add", "temp", "remove", "create", "delete", "prefix", "perm", "inherit",
            "check", "gui");

    private final NTHCore plugin;
    private final RolesModule module;

    public RolesCommand(NTHCore plugin, RolesModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            list(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list", "liste" -> list(sender);
            case "info" -> info(sender, args);
            case "set", "definir" -> set(sender, args, "set");
            case "add", "ajouter" -> set(sender, args, "add");
            case "temp", "temporaire" -> temp(sender, args);
            case "remove", "retirer", "del" -> set(sender, args, "remove");
            case "gui", "editeur", "editor" -> gui(sender);
            case "create", "creer" -> create(sender, args);
            case "delete", "suppr", "supprimer" -> delete(sender, args);
            case "prefix", "prefixe" -> prefix(sender, args);
            case "perm", "permission" -> editList(sender, args, "permissions", "roles.perm-usage");
            case "inherit", "heritage" -> editList(sender, args, "inherit", "roles.inherit-usage");
            case "check", "verifier" -> check(sender, args);
            default -> plugin.msg().send(sender, "general.unknown-command");
        }
        return true;
    }

    private boolean admin(CommandSender sender) {
        if (sender.hasPermission("nthcore.roles.admin")) {
            return true;
        }
        plugin.msg().send(sender, "general.no-permission");
        return false;
    }

    private void list(CommandSender sender) {
        plugin.msg().sendRaw(sender, "&8— &b&lRoles &8—");
        if (module.definitions().isEmpty()) {
            plugin.msg().send(sender, "roles.empty");
            return;
        }
        for (RolesModule.RoleDef def : module.definitions().values()) {
            plugin.msg().sendRaw(sender, "&8• " + Text.color(def.prefix()) + " &8(&f" + def.id()
                    + "&8) &7poids &f" + def.weight()
                    + (def.defaultRole() ? " &8| &adefaut" : "")
                    + " &8| &7perms &f" + def.permissions().size());
        }
    }

    private void info(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.msg().send(sender, "general.usage", "usage", "/role info <joueur>");
            return;
        }
        UUID target = resolve(args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return;
        }
        String name = Players.name(plugin, target);
        RolesModule.RoleDef primary = module.primaryRole(target);
        plugin.msg().sendRaw(sender, "&8— &bRoles de &f" + name + " &8—");
        plugin.msg().sendRaw(sender, "&7Role principal : "
                + (primary == null ? "&7aucun" : Text.color(primary.prefix()) + " &8(&f" + primary.id() + "&8)"));
        plugin.msg().sendRaw(sender, "&7Roles effectifs : &f" + String.join(", ", module.effectiveRoles(target)));
        plugin.msg().sendRaw(sender, "&7Attribues : &f" + (module.assigned(target).isEmpty()
                ? "aucun" : String.join(", ", module.assigned(target))));
    }

    private void set(CommandSender sender, String[] args, String action) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage", "/role " + args[0] + " <joueur> <role>");
            return;
        }
        UUID target = resolve(args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return;
        }
        RolesModule.RoleDef def = module.definition(args[2]);
        if (def == null) {
            plugin.msg().send(sender, "roles.not-found", "role", args[2]);
            return;
        }
        String name = Players.name(plugin, target);
        switch (action) {
            case "set" -> {
                module.setRoles(target, List.of(def.id()));
                plugin.msg().send(sender, "roles.set", "player", name, "role", def.id());
            }
            case "add" -> {
                module.addRole(target, def.id());
                plugin.msg().send(sender, "roles.added", "player", name, "role", def.id());
            }
            default -> {
                module.removeRole(target, def.id());
                plugin.msg().send(sender, "roles.removed", "player", name, "role", def.id());
            }
        }
        Fx.success(sender instanceof Player player ? player : null);
    }

    private void temp(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 4) {
            plugin.msg().send(sender, "general.usage", "usage", "/role temp <joueur> <role> <duree>");
            return;
        }
        UUID target = resolve(args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return;
        }
        RolesModule.RoleDef def = module.definition(args[2]);
        if (def == null) {
            plugin.msg().send(sender, "roles.not-found", "role", args[2]);
            return;
        }
        long duration;
        try {
            duration = Text.parseDuration(args[3]);
        } catch (IllegalArgumentException e) {
            plugin.msg().send(sender, "general.usage", "usage", "/role temp <joueur> <role> <duree>");
            return;
        }
        module.addRole(target, def.id(), duration);
        String name = Players.name(plugin, target);
        plugin.msg().send(sender, "roles.temp-set", "player", name, "role", def.id(),
                "time", Text.duration(duration));
        Fx.success(sender instanceof Player player ? player : null);
    }

    private void gui(CommandSender sender) {
        if (!admin(sender)) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return;
        }
        new RolesGui(plugin, module, player).open();
    }

    private void create(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage", "/role create <role> <prefixe>");
            return;
        }
        String clean = args[1].toLowerCase(Locale.ROOT);
        if (!clean.matches("[a-z0-9_-]{1,32}")) {
            plugin.msg().send(sender, "roles.invalid-id");
            return;
        }
        String prefix = join(args, 2);
        if (module.createRole(clean, prefix)) {
            plugin.msg().send(sender, "roles.created", "role", clean);
        } else {
            plugin.msg().send(sender, "roles.already", "role", args[1]);
        }
    }

    private void delete(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 2) {
            plugin.msg().send(sender, "general.usage", "usage", "/role delete <role>");
            return;
        }
        if (module.deleteRole(args[1])) {
            plugin.msg().send(sender, "roles.deleted", "role", args[1].toLowerCase(Locale.ROOT));
        } else {
            plugin.msg().send(sender, "roles.not-found", "role", args[1]);
        }
    }

    private void prefix(CommandSender sender, String[] args) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 2) {
            plugin.msg().send(sender, "general.usage", "usage", "/role prefix <role> <prefixe|reset>");
            return;
        }
        String value = args.length < 3 ? "reset" : join(args, 2);
        RolesModule.RoleDef def = module.definition(args[1]);
        if (def == null) {
            plugin.msg().send(sender, "roles.not-found", "role", args[1]);
            return;
        }
        String applied = value.equalsIgnoreCase("reset") ? "&7" + def.id() : value;
        module.setPrefix(def.id(), applied);
        plugin.msg().send(sender, "roles.prefix-set", "role", def.id(), "prefix", Text.color(applied));
    }

    private void editList(CommandSender sender, String[] args, String field, String usageKey) {
        if (!admin(sender)) {
            return;
        }
        if (args.length < 4) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/role " + args[0] + " <role> <add|remove> <valeur>");
            return;
        }
        String mode = args[2].toLowerCase(Locale.ROOT);
        boolean add = mode.startsWith("add") || mode.startsWith("ajout");
        boolean remove = mode.startsWith("rem") || mode.startsWith("retir") || mode.startsWith("del");
        if (!add && !remove) {
            plugin.msg().send(sender, "general.usage", "usage",
                    "/role " + args[0] + " <role> <add|remove> <valeur>");
            return;
        }
        if (!module.editList(args[1], field, args[3], add)) {
            plugin.msg().send(sender, "roles.not-found", "role", args[1]);
            return;
        }
        plugin.msg().send(sender, "roles.edited", "role", args[1].toLowerCase(Locale.ROOT), "value", args[3]);
    }

    private void check(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.msg().send(sender, "general.usage", "usage", "/role check <joueur> <permission>");
            return;
        }
        UUID target = resolve(args[1]);
        if (target == null) {
            plugin.msg().send(sender, "general.player-not-found", "player", args[1]);
            return;
        }
        Set<String> roles = module.effectiveRoles(target);
        boolean found = false;
        for (String role : roles) {
            RolesModule.RoleDef def = module.definition(role);
            if (def != null && def.permissions().contains(args[2])) {
                found = true;
                break;
            }
        }
        String name = Players.name(plugin, target);
        if (found) {
            plugin.msg().send(sender, "roles.check-yes", "player", name, "permission", args[2]);
        } else {
            plugin.msg().send(sender, "roles.check-no", "player", name, "permission", args[2]);
        }
    }

    private UUID resolve(String name) {
        return Players.find(plugin, name);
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
        if (args.length == 1) {
            return filter(SUBS, args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("create") || sub.equals("delete")) {
                return List.of();
            }
            if (sub.equals("set") || sub.equals("definir") || sub.equals("add") || sub.equals("ajouter")
                    || sub.equals("temp") || sub.equals("temporaire") || sub.equals("remove")
                    || sub.equals("retirer") || sub.equals("del") || sub.equals("info")
                    || sub.equals("check") || sub.equals("verifier")) {
                return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
            }
            return filter(new ArrayList<>(module.definitions().keySet()), args[1]);
        }
        if (args.length == 3) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("set") || sub.equals("definir") || sub.equals("add") || sub.equals("ajouter")
                    || sub.equals("temp") || sub.equals("temporaire") || sub.equals("remove")
                    || sub.equals("retirer") || sub.equals("del")) {
                return filter(new ArrayList<>(module.definitions().keySet()), args[2]);
            }
            if (sub.equals("perm") || sub.equals("permission") || sub.equals("inherit") || sub.equals("heritage")) {
                return filter(List.of("add", "remove"), args[2]);
            }
            if (sub.equals("check") || sub.equals("verifier")) {
                return filter(PermissionCatalog.all(plugin), args[2]);
            }
        }
        if (args.length == 4) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("temp") || sub.equals("temporaire")) {
                return filter(PermissionCatalog.DURATIONS, args[3]);
            }
            boolean add = args[2].toLowerCase(Locale.ROOT).startsWith("add")
                    || args[2].toLowerCase(Locale.ROOT).startsWith("ajout");
            if (sub.equals("perm") || sub.equals("permission")) {
                return add
                        ? filter(PermissionCatalog.all(plugin), args[3])
                        : filter(PermissionCatalog.forRole(module, args[1]), args[3]);
            }
            if (sub.equals("inherit") || sub.equals("heritage")) {
                return filter(PermissionCatalog.inheritChoices(module, args[1], add), args[3]);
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
