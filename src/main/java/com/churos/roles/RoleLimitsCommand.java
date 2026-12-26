package com.churos.roles;

import com.churos.ChurosSMP;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /role-limites <role> : edite les limites homes, kits et AH d'un role. */
public final class RoleLimitsCommand implements CommandExecutor, TabCompleter {

    private final ChurosSMP plugin;
    private final RolesModule module;

    public RoleLimitsCommand(ChurosSMP plugin, RolesModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("churos.roles.admin")) {
            plugin.msg().send(sender, "general.no-permission");
            return true;
        }
        if (args.length < 1) {
            plugin.msg().send(sender, "general.usage", "usage", "/role-limites <role>");
            return true;
        }
        RolesModule.RoleDef def = module.definition(args[0]);
        if (def == null) {
            plugin.msg().send(sender, "roles.not-found", "role", args[0]);
            return true;
        }
        if (sender instanceof Player player) {
            new RoleLimitsGui(plugin, module, player, def.id()).open();
            return true;
        }
        for (String type : List.of("homes", "kits", "ah")) {
            int value = module.limit(def.id(), type);
            String shown = value == RolesModule.UNSET ? "defaut" : value < 0 ? "illimite" : String.valueOf(value);
            plugin.msg().sendRaw(sender, "&7" + type + " : &f" + shown);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String id : module.definitions().keySet()) {
            if (id.startsWith(prefix)) {
                out.add(id);
            }
        }
        return out;
    }
}
