package com.nthcore.auth;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Text;
import com.nthcore.storage.AuthDao;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

/** Commandes /register, /login et /changepassword. */
public final class AuthCommand implements CommandExecutor {

    private final NTHCore plugin;
    private final AuthModule module;

    public AuthCommand(NTHCore plugin, AuthModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "register" -> register(player, args);
            case "login" -> login(player, args);
            case "changepassword" -> changePassword(player, args);
            default -> {
                return true;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- register

    private void register(Player player, String[] args) {
        if (module.isAuthenticated(player.getUniqueId())) {
            plugin.msg().send(player, "auth.register.already");
            return;
        }
        if (plugin.authDao().exists(player.getUniqueId())) {
            plugin.msg().send(player, "auth.register.already");
            return;
        }
        if (args.length < 2) {
            plugin.msg().send(player, "auth.register.usage");
            return;
        }
        String password = args[0];
        String confirmation = args[1];
        if (password.length() < module.minPasswordLength()) {
            plugin.msg().send(player, "auth.register.short", "min", module.minPasswordLength());
            return;
        }
        if (!password.equals(confirmation)) {
            plugin.msg().send(player, "auth.register.mismatch");
            return;
        }
        if (!module.beginCheck(player.getUniqueId())) {
            plugin.msg().send(player, "general.wait");
            return;
        }
        String name = player.getName();
        plugin.async(() -> {
            String hash = module.hash(password);
            plugin.sync(() -> {
                module.endCheck(player.getUniqueId());
                if (!player.isOnline()) {
                    return;
                }
                try {
                    plugin.authDao().create(player.getUniqueId(), name, hash);
                    plugin.msg().send(player, "auth.register.success");
                    Fx.success(player);
                } catch (RuntimeException e) {
                    // Compte cree entre temps (double clic) : on reste coherent.
                    plugin.msg().send(player, "auth.register.already");
                }
            });
        });
    }

    // ------------------------------------------------------------------- login

    private void login(Player player, String[] args) {
        if (module.isAuthenticated(player.getUniqueId())) {
            plugin.msg().send(player, "auth.login.already");
            return;
        }
        if (args.length < 1) {
            plugin.msg().send(player, "auth.login.required");
            return;
        }
        AuthDao.AuthRecord record = plugin.authDao().get(player.getUniqueId());
        if (record == null) {
            plugin.msg().send(player, "auth.login.not-registered");
            return;
        }
        long now = System.currentTimeMillis();
        if (record.lockedUntil() > now) {
            plugin.msg().send(player, "auth.login.locked", "time", Text.duration(record.lockedUntil() - now));
            return;
        }
        if (!module.beginCheck(player.getUniqueId())) {
            plugin.msg().send(player, "general.wait");
            return;
        }
        String password = args[0];
        plugin.async(() -> {
            boolean valid = module.verify(password, record.hash());
            plugin.sync(() -> {
                module.endCheck(player.getUniqueId());
                if (!player.isOnline()) {
                    return;
                }
                if (!valid) {
                    handleFailure(player, record);
                    return;
                }
                plugin.authDao().recordLogin(player.getUniqueId());
                plugin.authDao().setSession(player.getUniqueId(), System.currentTimeMillis() + module.sessionMillis());
                module.authenticate(player, "auth.login.success");
            });
        });
    }

    private void handleFailure(Player player, AuthDao.AuthRecord record) {
        int attempts = record.failed() + 1;
        if (attempts >= module.maxAttempts()) {
            plugin.authDao().setFailed(player.getUniqueId(), 0);
            plugin.authDao().setLockedUntil(player.getUniqueId(), System.currentTimeMillis() + module.lockMillis());
            plugin.msg().send(player, "auth.login.locked", "time", Text.duration(module.lockMillis()));
        } else {
            plugin.authDao().setFailed(player.getUniqueId(), attempts);
            plugin.msg().send(player, "auth.login.wrong", "left", module.maxAttempts() - attempts);
            Fx.error(player);
        }
    }

    // ---------------------------------------------------------- change password

    private void changePassword(Player player, String[] args) {
        if (!module.isAuthenticated(player.getUniqueId())) {
            plugin.msg().send(player, "auth.login.required");
            return;
        }
        if (args.length < 2) {
            plugin.msg().send(player, "auth.change.usage");
            return;
        }
        String oldPassword = args[0];
        String newPassword = args[1];
        if (newPassword.length() < module.minPasswordLength()) {
            plugin.msg().send(player, "auth.register.short", "min", module.minPasswordLength());
            return;
        }
        if (oldPassword.equals(newPassword)) {
            plugin.msg().send(player, "auth.password.same");
            return;
        }
        AuthDao.AuthRecord record = plugin.authDao().get(player.getUniqueId());
        if (record == null) {
            plugin.msg().send(player, "auth.login.not-registered");
            return;
        }
        if (!module.beginCheck(player.getUniqueId())) {
            plugin.msg().send(player, "general.wait");
            return;
        }
        plugin.async(() -> {
            boolean valid = module.verify(oldPassword, record.hash());
            String hash = valid ? module.hash(newPassword) : null;
            plugin.sync(() -> {
                module.endCheck(player.getUniqueId());
                if (!player.isOnline()) {
                    return;
                }
                if (!valid) {
                    plugin.msg().send(player, "auth.change.wrong");
                    Fx.error(player);
                    return;
                }
                plugin.authDao().updatePassword(player.getUniqueId(), hash);
                plugin.msg().send(player, "auth.change.success");
                Fx.success(player);
            });
        });
    }
}
