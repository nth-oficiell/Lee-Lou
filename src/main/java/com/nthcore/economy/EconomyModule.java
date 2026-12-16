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
    private BukkitTask interestTask;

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
        interestTask = Bukkit.getScheduler().runTaskTimer(plugin, this::payInterest, 600L, 600L);
    }

    @Override
    public void disable() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        if (interestTask != null) {
            interestTask.cancel();
        }
        plugin.accounts().flushAll();
    }

    /** Interets bancaires automatiques : un pourcentage de la banque, plafonne. */
    private void payInterest() {
        var conf = plugin.cfg().economy();
        if (!conf.bool("bank.interest.enabled", true)) {
            return;
        }
        double percent = Math.max(0D, conf.dec("bank.interest.percent", 2D));
        long max = Math.max(0L, conf.money("bank.interest.max", "1000000"));
        long intervalMs = Math.max(1, conf.integer("bank.interest.interval-hours", 24)) * 3_600_000L;
        long now = System.currentTimeMillis();
        for (org.bukkit.entity.Player player : Bukkit.getOnlinePlayers()) {
            Account account = plugin.accounts().get(player.getUniqueId());
            if (account.bank <= 0) {
                continue;
            }
            long last;
            try {
                last = Long.parseLong(plugin.prefs().get(player.getUniqueId(), "bank.interest.last", "0"));
            } catch (NumberFormatException e) {
                last = 0L;
            }
            if (last > 0 && now - last < intervalMs) {
                continue;
            }
            long payout = Math.min(max, Math.round(account.bank * (percent / 100D)));
            plugin.prefs().set(player.getUniqueId(), "bank.interest.last", String.valueOf(now));
            if (payout <= 0) {
                continue;
            }
            account.bank += payout;
            plugin.accounts().markDirty(account);
            plugin.economy().log(player.getUniqueId(), "INTERETS", payout, "Interets bancaires");
            plugin.msg().send(player, "economy.bank.interest-paid",
                    "amount", Text.money(payout), "balance", Text.money(account.bank));
            com.nthcore.core.Fx.money(player);
        }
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
