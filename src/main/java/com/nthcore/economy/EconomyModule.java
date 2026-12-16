package com.nthcore.economy;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.economy.command.ArgentCommand;
import com.nthcore.economy.command.BalanceCommand;
import com.nthcore.economy.command.BaltopCommand;
import com.nthcore.economy.command.BankCommand;
import com.nthcore.economy.command.DepositCommand;
import com.nthcore.economy.command.PayCommand;
import com.nthcore.economy.command.WithdrawCommand;
import com.nthcore.model.Account;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

/** Module economie : soldes, banque, paie, classement. */
public final class EconomyModule implements Module, Listener {

    private final NTHCore plugin;
    private BukkitTask saveTask;

    public EconomyModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "economy";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("balance", new BalanceCommand(plugin));
        plugin.command("pay", new PayCommand(plugin));
        plugin.command("baltop", new BaltopCommand(plugin));
        plugin.command("bank", new BankCommand(plugin));
        plugin.command("deposit", new DepositCommand(plugin));
        plugin.command("withdraw", new WithdrawCommand(plugin));
        plugin.command("argent", new ArgentCommand(plugin));

        long period = Math.max(20L, plugin.cfg().economy().integer("autosave-interval-seconds", 5) * 20L);
        saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> plugin.accounts().flushDirty(),
                period, period);
    }

    @Override
    public void disable() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        plugin.accounts().flushAll();
    }

    @Override
    public void reload() {
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Account account = plugin.accounts().getOrCreate(event.getPlayer().getUniqueId(), event.getPlayer().getName());
        if (account.fresh) {
            account.fresh = false;
            long starting = Math.max(Text.parseMoney("10000000"),
                    Text.parseMoney(plugin.cfg().economy().str("starting-balance", "10000000")));
            account.balance = Math.max(0L, starting);
            plugin.accounts().save(account);
            plugin.msg().send(event.getPlayer(), "economy.welcome-bonus", "amount", Text.money(starting));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.accounts().unload(event.getPlayer().getUniqueId());
    }
}
