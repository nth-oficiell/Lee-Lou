package com.nthcore;

import com.nthcore.aliases.AliasModule;
import com.nthcore.anticheat.AntiCheatModule;
import com.nthcore.auction.AuctionModule;
import com.nthcore.bedwars.BedWarsModule;
import com.nthcore.auth.AuthModule;
import com.nthcore.boost.BoostModule;
import com.nthcore.combat.CombatModule;
import com.nthcore.roles.RolesModule;
import com.nthcore.shards.ShardsModule;
import com.nthcore.core.ChatInput;
import com.nthcore.core.Configs;
import com.nthcore.core.Msg;
import com.nthcore.core.ModuleManager;
import com.nthcore.core.Prefs;
import com.nthcore.command.NTHCoreCommand;
import com.nthcore.crates.CratesModule;
import com.nthcore.duel.DuelModule;
import com.nthcore.events.EventModule;
import com.nthcore.economy.Accounts;
import com.nthcore.economy.Economy;
import com.nthcore.economy.EconomyModule;
import com.nthcore.gui.GuiManager;
import com.nthcore.homes.HomesModule;
import com.nthcore.kits.KitsModule;
import com.nthcore.maintenance.MaintenanceModule;
import com.nthcore.menu.MenuModule;
import com.nthcore.moderation.ModerationModule;
import com.nthcore.orders.OrdersModule;
import com.nthcore.profile.ProfileModule;
import com.nthcore.ranks.RanksModule;
import com.nthcore.rewards.RewardsModule;
import com.nthcore.schematics.SchematicsModule;
import com.nthcore.sell.SellModule;
import com.nthcore.shop.ShopModule;
import com.nthcore.social.SocialModule;
import com.nthcore.staffmode.StaffModeModule;
import com.nthcore.staff.StaffModule;
import com.nthcore.storage.AccountsDao;
import com.nthcore.storage.AuthDao;
import com.nthcore.storage.BankDao;
import com.nthcore.storage.Database;
import com.nthcore.storage.HomesDao;
import com.nthcore.storage.MarketDao;
import com.nthcore.storage.ProgressDao;
import com.nthcore.storage.SanctionsDao;
import com.nthcore.storage.Schema;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.sql.SQLException;
import java.util.logging.Level;

/**
 * NTHCore : point d'entree du plugin. Toute la logique est repartie dans des
 * modules independants, relies uniquement par les services du noyau.
 */
public final class NTHCore extends JavaPlugin {

    private static NTHCore instance;

    private Configs configs;
    private Msg msg;
    private Database database;
    private AccountsDao accountsDao;
    private HomesDao homesDao;
    private SanctionsDao sanctionsDao;
    private MarketDao marketDao;
    private ProgressDao progressDao;
    private AuthDao authDao;
    private BankDao bankDao;
    private Accounts accounts;
    private Economy economy;
    private Prefs prefs;
    private GuiManager guis;
    private ChatInput input;
    private ModuleManager modules;
    private com.nthcore.core.TpsAlert tpsAlert;

    public static NTHCore get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        long start = System.currentTimeMillis();
        try {
            this.configs = new Configs(this);
            this.configs.loadAll();
            this.msg = new Msg(this);

            this.database = new Database(this);
            this.database.connect();
            new Schema(this).create();

            this.accountsDao = new AccountsDao(database);
            this.homesDao = new HomesDao(database);
            this.sanctionsDao = new SanctionsDao(database);
            this.marketDao = new MarketDao(database);
            this.progressDao = new ProgressDao(database);
            this.authDao = new AuthDao(database);
            this.bankDao = new BankDao(database);

            this.accounts = new Accounts(this);
            this.economy = new Economy(this);
            this.prefs = new Prefs(this);

            this.guis = new GuiManager(this);
            this.guis.enable();
            this.input = new ChatInput(this);
            this.input.enable();

            this.modules = new ModuleManager(this);
            registerModules();
            modules.enableAll();

            command("nthcore", new NTHCoreCommand(this));
            command("stats-serveur", new com.nthcore.command.ServerStatsCommand(this));
            this.tpsAlert = new com.nthcore.core.TpsAlert(this);
            this.tpsAlert.start();

            getLogger().info("NTHCore " + getPluginMeta().getVersion() + " active en "
                    + (System.currentTimeMillis() - start) + " ms (" + modules.ids().size() + " modules).");
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Connexion a la base de donnees impossible. Plugin desactive.", e);
            getServer().getPluginManager().disablePlugin(this);
        } catch (Throwable t) {
            getLogger().log(Level.SEVERE, "Echec critique au demarrage de NTHCore. Plugin desactive.", t);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    private void registerModules() {
        modules.register(new EconomyModule(this));
        modules.register(new ShopModule(this));
        modules.register(new SellModule(this));
        modules.register(new OrdersModule(this));
        modules.register(new AuctionModule(this));
        modules.register(new ModerationModule(this));
        modules.register(new AuthModule(this));
        modules.register(new HomesModule(this));
        modules.register(new RewardsModule(this));
        modules.register(new ProfileModule(this));
        modules.register(new RolesModule(this));
        modules.register(new BoostModule(this));
        modules.register(new KitsModule(this));
        modules.register(new ShardsModule(this));
        modules.register(new CombatModule(this));
        modules.register(new StaffModule(this));
        modules.register(new MenuModule(this));
        modules.register(new DuelModule(this));
        modules.register(new SchematicsModule(this));
        modules.register(new SocialModule(this));
        modules.register(new CratesModule(this));
        modules.register(new RanksModule(this));
        modules.register(new StaffModeModule(this));
        modules.register(new AntiCheatModule(this));
        modules.register(new MaintenanceModule(this));
        modules.register(new AliasModule(this));
        modules.register(new BedWarsModule(this));
        modules.register(new EventModule(this));
    }

    @Override
    public void onDisable() {
        if (tpsAlert != null) {
            tpsAlert.stop();
        }
        if (modules != null) {
            modules.disableAll();
        }
        if (accounts != null) {
            accounts.flushAll();
        }
        if (guis != null) {
            guis.disable();
        }
        if (database != null) {
            database.close();
        }
        instance = null;
        getLogger().info("NTHCore desactive.");
    }

    /** Recharge la configuration, les messages et tous les modules. */
    public boolean reloadAll() {
        try {
            configs.reloadAll();
            msg.reload();
            prefs.reload();
            modules.reloadAll();
            guis.reload();
            return true;
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Echec du rechargement", e);
            return false;
        }
    }

    /** Associe executeur et completions a une commande declaree dans plugin.yml. */
    public void command(String name, Object executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().warning("Commande absente de plugin.yml : " + name);
            return;
        }
        if (executor instanceof CommandExecutor commandExecutor) {
            command.setExecutor(commandExecutor);
        }
        if (executor instanceof TabCompleter tabCompleter) {
            command.setTabCompleter(tabCompleter);
        }
    }

    public void sync(Runnable runnable) {
        if (!isEnabled()) {
            return;
        }
        getServer().getScheduler().runTask(this, runnable);
    }

    public void async(Runnable runnable) {
        if (!isEnabled()) {
            return;
        }
        getServer().getScheduler().runTaskAsynchronously(this, runnable);
    }

    public void later(Runnable runnable, long ticks) {
        if (!isEnabled()) {
            return;
        }
        getServer().getScheduler().runTaskLater(this, runnable, ticks);
    }

    public void timer(Runnable runnable, long delay, long period) {
        if (!isEnabled()) {
            return;
        }
        getServer().getScheduler().runTaskTimer(this, runnable, delay, period);
    }

    public Configs cfg() {
        return configs;
    }

    public Msg msg() {
        return msg;
    }

    public Database db() {
        return database;
    }

    public AccountsDao accountsDao() {
        return accountsDao;
    }

    public HomesDao homesDao() {
        return homesDao;
    }

    public SanctionsDao sanctionsDao() {
        return sanctionsDao;
    }

    public MarketDao marketDao() {
        return marketDao;
    }

    public ProgressDao progress() {
        return progressDao;
    }

    public AuthDao authDao() {
        return authDao;
    }

    public BankDao bankDao() {
        return bankDao;
    }

    public Accounts accounts() {
        return accounts;
    }

    public Economy economy() {
        return economy;
    }

    public Prefs prefs() {
        return prefs;
    }

    public GuiManager guis() {
        return guis;
    }

    public ChatInput input() {
        return input;
    }

    public ModuleManager modules() {
        return modules;
    }
}
