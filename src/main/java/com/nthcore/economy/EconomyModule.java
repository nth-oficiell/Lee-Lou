package com.nthcore.economy;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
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

import java.util.List;

/** Module economie : soldes, banque, paie, classement. */
public final class EconomyModule implements Module, Listener {

    private static final int ECONOMY_VERSION = 2;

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
        migrateConfig();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("balance", new BalanceCommand(plugin));
        plugin.command("pay", new PayCommand(plugin));
        plugin.command("baltop", new BaltopCommand(plugin));
        plugin.command("bank", new BankCommand(plugin));
        plugin.command("deposit", new DepositCommand(plugin));
        plugin.command("withdraw", new WithdrawCommand(plugin));
        plugin.command("argent", new ArgentCommand(plugin));
        XpBottleCommand xpBottle = new XpBottleCommand(plugin);
        plugin.command("bouteille-xp", xpBottle);
        Bukkit.getPluginManager().registerEvents(xpBottle, plugin);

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

    /** Reequilibre une seule fois economy.yml : echelle /20 (10M -> 500k). */
    private void migrateConfig() {
        Conf conf = plugin.cfg().economy();
        if (conf.integer("economy-version", 1) >= ECONOMY_VERSION) {
            return;
        }
        double starting = conf.dec("starting-balance", 1000D);
        conf.raw().set("starting-balance", starting >= 500_000D ? round2(starting / 20D) : 500_000D);
        double confirm = conf.dec("pay.confirm-threshold", 10000D);
        conf.raw().set("pay.confirm-threshold", confirm >= 50_000D ? round2(confirm / 20D) : 50_000D);
        double interestMax = conf.dec("bank.interest.max", 10000D);
        conf.raw().set("bank.interest.max", interestMax >= 50_000D ? round2(interestMax / 20D) : 50_000D);
        List<java.util.Map<String, Object>> brackets = List.of(
                bracket(0L, 1), bracket(50_000L, 2), bracket(500_000L, 3), bracket(5_000_000L, 5));
        conf.raw().set("pay.progressive.brackets", brackets);
        conf.raw().set("economy-version", ECONOMY_VERSION);
        conf.save();
        plugin.getLogger().info("Economie : solde de depart, seuils et plafond reechelonnes (economie /20).");
    }

    private static java.util.Map<String, Object> bracket(long threshold, int percent) {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("threshold", threshold);
        map.put("percent", percent);
        return map;
    }

    private static double round2(double value) {
        return Math.round(value * 100D) / 100D;
    }

    /** Interets bancaires automatiques : un pourcentage de la banque, plafonne. */
    private void payInterest() {
        var conf = plugin.cfg().economy();
        if (!conf.bool("bank.interest.enabled", true)) {
            return;
        }
        double percent = Math.max(0D, conf.dec("bank.interest.percent", 2D));
        long max = Math.max(0L, conf.money("bank.interest.max", "50000"));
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
            if (last <= 0L) {
                // Premier passage : on fixe le point de depart sans verser d'interets immediatement.
                plugin.prefs().set(player.getUniqueId(), "bank.interest.last", String.valueOf(now));
                continue;
            }
            long elapsed = now - last;
            if (elapsed < intervalMs) {
                continue;
            }
            long elapsedPeriods = elapsed / intervalMs;
            // Rattrapage des periodes hors ligne, plafonne a 30 periodes.
            long periods = Math.min(elapsedPeriods, 30L);
            long nextLast = elapsedPeriods > 30L ? now : last + elapsedPeriods * intervalMs;
            long perPeriod = Math.min(max, Math.round(account.bank * (percent / 100D)));
            long payout = perPeriod <= 0 ? 0L
                    : (perPeriod > Long.MAX_VALUE / periods ? Long.MAX_VALUE : perPeriod * periods);
            plugin.prefs().set(player.getUniqueId(), "bank.interest.last", String.valueOf(nextLast));
            if (payout <= 0) {
                continue;
            }
            long newBank = plugin.economy().addBank(player.getUniqueId(), payout);
            plugin.economy().log(player.getUniqueId(), "INTERETS", payout, "Interets bancaires");
            plugin.msg().send(player, "economy.bank.interest-paid",
                    "amount", Text.money(payout), "balance", Text.money(newBank));
            com.nthcore.core.Fx.money(player);
        }
    }

    @Override
    public void reload() {
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Account account = plugin.accounts().getOrCreate(event.getPlayer().getUniqueId(), event.getPlayer().getName());
        if (!account.starterGranted) {
            account.fresh = false;
            account.starterGranted = true;
            long starting = Math.max(0L,
                    Text.parseMoney(plugin.cfg().economy().str("starting-balance", "500000")));
            // Ne jamais ecraser un argent deja credite avant la premiere connexion.
            long before = account.balance;
            account.balance = Math.max(account.balance, Math.max(0L, starting));
            plugin.accounts().markDirty(account);
            plugin.accounts().save(account);
            if (account.balance > before) {
                plugin.msg().send(event.getPlayer(), "economy.welcome-bonus",
                        "amount", Text.money(account.balance - before));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.accounts().unload(event.getPlayer().getUniqueId());
    }
}
