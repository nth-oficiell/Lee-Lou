package com.nthcore.economy;

import com.nthcore.NTHCore;
import com.nthcore.core.Text;
import com.nthcore.model.Account;
import com.nthcore.model.BankEntry;
import com.nthcore.storage.BankDao;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Economie centrale. Toutes les operations qui touchent plusieurs soldes sont
 * synchronisees sur un verrou unique : aucun solde ne peut etre duplique par
 * deux clics simultanes.
 */
public final class Economy {

    private final NTHCore plugin;
    private final Accounts accounts;
    private final BankDao bankDao;
    private final Object lock = new Object();

    public Economy(NTHCore plugin) {
        this.plugin = plugin;
        this.accounts = plugin.accounts();
        this.bankDao = plugin.bankDao();
    }

    public Accounts accounts() {
        return accounts;
    }

    public Account account(UUID uuid) {
        return accounts.get(uuid);
    }

    public String nameOf(UUID uuid) {
        return accounts.nameOf(uuid);
    }

    public long balance(UUID uuid) {
        return accounts.get(uuid).balance;
    }

    public long bank(UUID uuid) {
        return accounts.get(uuid).bank;
    }

    public long total(UUID uuid) {
        Account account = accounts.get(uuid);
        return account.balance + account.bank;
    }

    public boolean has(UUID uuid, long cents) {
        return cents > 0 && accounts.get(uuid).balance >= cents;
    }

    public boolean withdraw(UUID uuid, long cents) {
        if (cents <= 0) {
            return false;
        }
        synchronized (lock) {
            Account account = accounts.get(uuid);
            if (account.balance < cents) {
                return false;
            }
            account.balance -= cents;
            accounts.markDirty(account);
            return true;
        }
    }

    public void deposit(UUID uuid, long cents) {
        if (cents <= 0) {
            return;
        }
        long gain = cents;
        com.nthcore.boost.BoostModule boost = plugin.modules() == null ? null
                : plugin.modules().get("boost", com.nthcore.boost.BoostModule.class);
        if (boost != null) {
            gain = boost.applyMoney(uuid, gain);
        }
        if (gain <= 0) {
            return;
        }
        synchronized (lock) {
            Account account = accounts.get(uuid);
            account.balance += gain;
            account.earned += gain;
            accounts.markDirty(account);
        }
    }

    /** Deposer de l'argent gagne sans le compter comme revenu (remboursements). */
    public void refund(UUID uuid, long cents) {
        if (cents <= 0) {
            return;
        }
        synchronized (lock) {
            Account account = accounts.get(uuid);
            account.balance += cents;
            accounts.markDirty(account);
        }
    }

    public void set(UUID uuid, long cents) {
        synchronized (lock) {
            Account account = accounts.get(uuid);
            account.balance = Math.max(0, cents);
            accounts.markDirty(account);
        }
    }

    /** Transfert atomique entre deux comptes. */
    public boolean transfer(UUID from, UUID to, long cents) {
        if (cents <= 0 || from.equals(to)) {
            return false;
        }
        synchronized (lock) {
            Account source = accounts.get(from);
            Account target = accounts.get(to);
            if (source.balance < cents) {
                return false;
            }
            source.balance -= cents;
            target.balance += cents;
            target.earned += cents;
            accounts.markDirty(source);
            accounts.markDirty(target);
            return true;
        }
    }

    /** Transfert atomique avec une taxe prelevee sur le montant recu. */
    public boolean transferWithTax(UUID from, UUID to, long amount, long tax) {
        if (amount <= 0 || from.equals(to)) {
            return false;
        }
        long cut = Math.max(0L, Math.min(tax, amount));
        synchronized (lock) {
            Account source = accounts.get(from);
            Account target = accounts.get(to);
            if (source.balance < amount) {
                return false;
            }
            source.balance -= amount;
            long received = amount - cut;
            target.balance += received;
            target.earned += received;
            accounts.markDirty(source);
            accounts.markDirty(target);
            return true;
        }
    }

    /** Ajoute un montant a la banque d'un joueur sous verrou. Retourne le nouveau solde bancaire. */
    public long addBank(UUID uuid, long cents) {
        synchronized (lock) {
            Account account = accounts.get(uuid);
            if (cents > 0) {
                account.bank = account.bank > Long.MAX_VALUE - cents ? Long.MAX_VALUE : account.bank + cents;
                accounts.markDirty(account);
            }
            return account.bank;
        }
    }

    public boolean bankDeposit(UUID uuid, long cents) {
        if (cents <= 0) {
            return false;
        }
        synchronized (lock) {
            Account account = accounts.get(uuid);
            if (account.balance < cents) {
                return false;
            }
            account.balance -= cents;
            account.bank += cents;
            accounts.markDirty(account);
            bankDao.log(uuid, "DEPOT", cents, "Depot en banque");
            return true;
        }
    }

    public boolean bankWithdraw(UUID uuid, long cents) {
        if (cents <= 0) {
            return false;
        }
        synchronized (lock) {
            Account account = accounts.get(uuid);
            if (account.bank < cents) {
                return false;
            }
            account.bank -= cents;
            account.balance += cents;
            accounts.markDirty(account);
            bankDao.log(uuid, "RETRAIT", cents, "Retrait de la banque");
            return true;
        }
    }

    public void log(UUID uuid, String type, long amount, String detail) {
        bankDao.log(uuid, type, amount, detail == null ? "" : detail);
    }

    public List<BankEntry> history(UUID uuid, int limit) {
        return bankDao.history(uuid, Math.max(1, Math.min(100, limit)));
    }

    public List<Account> top(String column, int limit) {
        return accounts.top(column, limit);
    }

    // ------------------------------------------------------------------- xp

    public long xpNeeded(int level) {
        long base = plugin.cfg().economy().lng("levels.base-xp", 500L);
        double growth = plugin.cfg().economy().dec("levels.growth", 1.35D);
        return Math.max(1L, Math.round(base * Math.pow(growth, Math.max(0, level - 1))));
    }

    public long xpForLevel(int level) {
        long total = 0L;
        for (int i = 1; i < level; i++) {
            total += xpNeeded(i);
        }
        return total;
    }

    /** Ajoute de l'XP et gere les montees de niveau. Retourne true si niveau superieur. */
    public boolean addXp(UUID uuid, long amount) {
        if (amount <= 0) {
            return false;
        }
        com.nthcore.boost.BoostModule boost = plugin.modules() == null ? null
                : plugin.modules().get("boost", com.nthcore.boost.BoostModule.class);
        if (boost != null) {
            amount = boost.applyXp(uuid, amount);
        }
        if (amount <= 0) {
            return false;
        }
        synchronized (lock) {
            Account account = accounts.get(uuid);
            int before = account.level;
            account.xp += amount;
            long remaining = account.xp;
            int level = 1;
            while (remaining >= xpNeeded(level) && level < 1000) {
                remaining -= xpNeeded(level);
                level++;
            }
            account.level = level;
            accounts.markDirty(account);
            if (level > before) {
                org.bukkit.entity.Player online = org.bukkit.Bukkit.getPlayer(uuid);
                if (online != null) {
                    plugin.msg().send(online, "profile.level.up", "level", level);
                    com.nthcore.core.Fx.success(online);
                }
            }
            return level > before;
        }
    }

    public int levelProgressPercent(Account account) {
        long needed = xpNeeded(account.level);
        long previous = xpForLevel(account.level);
        long inLevel = Math.max(0L, account.xp - previous);
        return (int) Math.max(0, Math.min(100, Math.round(inNeeded(inLevel, needed) * 100D)));
    }

    private double inNeeded(long inLevel, long needed) {
        return needed <= 0 ? 0D : (double) inLevel / (double) needed;
    }

    public long xpInCurrentLevel(Account account) {
        return Math.max(0L, account.xp - xpForLevel(account.level));
    }

    public long xpRequiredForNextLevel(Account account) {
        return xpNeeded(account.level);
    }

    // ------------------------------------------------------------------ taxes

    public long taxPercent(long amount, double percent) {
        if (amount <= 0 || percent <= 0) {
            return 0L;
        }
        return Math.round(amount * (percent / 100D));
    }

    public long payTax(long amount) {
        return taxPercent(amount, plugin.cfg().economy().dec("pay.tax-percent", 0D));
    }

    /** Taxe progressive de /pay selon la richesse (especes + banque) du payeur. */
    public long payTax(UUID payer, long amount) {
        return taxPercent(amount, payTaxPercent(payer));
    }

    public double payTaxPercent(UUID payer) {
        var conf = plugin.cfg().economy();
        double fallback = Math.max(0D, conf.dec("pay.tax-percent", 2D));
        if (!conf.bool("pay.progressive.enabled", true)) {
            return fallback;
        }
        long wealth = total(payer);
        double percent = fallback;
        for (Map<?, ?> bracket : conf.maps("pay.progressive.brackets")) {
            Object rawThreshold = bracket.get("threshold");
            long threshold = rawThreshold instanceof Number n ? Math.round(n.doubleValue() * 100D) : 0L;
            Object rawPercent = bracket.get("percent");
            double value = rawPercent instanceof Number n ? n.doubleValue() : fallback;
            if (wealth >= threshold) {
                percent = value;
            }
        }
        return Math.max(0D, percent);
    }

    public String format(long cents) {
        return Text.money(cents);
    }
}
