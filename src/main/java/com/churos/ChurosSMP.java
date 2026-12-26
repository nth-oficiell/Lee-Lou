package com.churos;

import com.churos.aliases.AliasModule;
import com.churos.auction.AuctionModule;
import com.churos.bedwars.BedWarsModule;
import com.churos.auth.AuthModule;
import com.churos.boost.BoostModule;
import com.churos.combat.CombatModule;
import com.churos.roles.RolesModule;
import com.churos.shards.ShardsModule;
import com.churos.core.ChatInput;
import com.churos.core.Configs;
import com.churos.core.Msg;
import com.churos.core.ModuleManager;
import com.churos.core.Prefs;
import com.churos.command.ChurosSMPCommand;
import com.churos.crates.CratesModule;
import com.churos.duel.DuelModule;
import com.churos.events.EventModule;
import com.churos.economy.Accounts;
import com.churos.economy.Economy;
import com.churos.economy.EconomyModule;
import com.churos.gui.GuiManager;
import com.churos.homes.HomesModule;
import com.churos.kits.KitsModule;
import com.churos.maintenance.MaintenanceModule;
import com.churos.menu.MenuModule;
import com.churos.moderation.ModerationModule;
import com.churos.orders.OrdersModule;
import com.churos.profile.ProfileModule;
import com.churos.ranks.RanksModule;
import com.churos.rewards.RewardsModule;
import com.churos.schematics.SchematicsModule;
import com.churos.sell.SellModule;
import com.churos.shop.ShopModule;
import com.churos.social.SocialModule;
import com.churos.staffmode.StaffModeModule;
import com.churos.staff.StaffModule;
import com.churos.storage.AccountsDao;
import com.churos.storage.AuthDao;
import com.churos.storage.BankDao;
import com.churos.storage.Database;
import com.churos.storage.HomesDao;
import com.churos.storage.MarketDao;
import com.churos.storage.ProgressDao;
import com.churos.storage.SanctionsDao;
import com.churos.storage.Schema;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.stream.Stream;

/**
 * ChurosSMP : point d'entree du plugin. Toute la logique est repartie dans des
 * modules independants, relies uniquement par les services du noyau.
 */
public final class ChurosSMP extends JavaPlugin {

    private static ChurosSMP instance;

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
    private com.churos.core.TpsAlert tpsAlert;

    public static ChurosSMP get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        long start = System.currentTimeMillis();
        migrateLegacyData();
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

            command("churos", new ChurosSMPCommand(this));
            command("stats-serveur", new com.churos.command.ServerStatsCommand(this));
            this.tpsAlert = new com.churos.core.TpsAlert(this);
            this.tpsAlert.start();

            getLogger().info("CHUROS SMP " + getPluginMeta().getVersion() + " active en "
                    + (System.currentTimeMillis() - start) + " ms (" + modules.ids().size() + " modules).");
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Connexion a la base de donnees impossible. Plugin desactive.", e);
            getServer().getPluginManager().disablePlugin(this);
        } catch (Throwable t) {
            getLogger().log(Level.SEVERE, "Echec critique au demarrage de CHUROS SMP. Plugin desactive.", t);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    /**
     * Copie plugins/NTHCore vers plugins/ChurosSMP au premier demarrage apres le
     * renommage du plugin : base renommee churos.db et permissions nthcore.* -> churos.*.
     */
    private void migrateLegacyData() {
        try {
            File data = getDataFolder();
            if (new File(data, "config.yml").exists()) {
                return;
            }
            File legacy = new File(data.getParentFile(), "NTHCore");
            if (!legacy.isDirectory()) {
                return;
            }
            Path src = legacy.toPath();
            Path dst = data.toPath();
            Files.createDirectories(dst);
            try (Stream<Path> paths = Files.walk(src)) {
                for (Path path : (Iterable<Path>) paths::iterator) {
                    Path relative = src.relativize(path);
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(dst.resolve(relative.toString()));
                        continue;
                    }
                    String name = path.getFileName().toString();
                    Path target = dst.resolve(relative.toString());
                    if (name.startsWith("nthcore.db")) {
                        target = dst.resolve(relative.toString().replace("nthcore.db", "churos.db"));
                    }
                    Files.createDirectories(target.getParent());
                    byte[] content = Files.readAllBytes(path);
                    if (name.endsWith(".yml")) {
                        content = new String(content, StandardCharsets.UTF_8)
                                .replace("nthcore.", "churos.")
                                .getBytes(StandardCharsets.UTF_8);
                    }
                    Files.write(target, content);
                }
            }
            getLogger().info("Donnees de l'ancien plugin NTHCore copiees vers " + data.getName() + ".");
        } catch (IOException | RuntimeException e) {
            getLogger().log(Level.WARNING, "Migration des donnees de l'ancien plugin NTHCore impossible.", e);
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
        modules.register(new menu.matrixdetector.AuxCoreModule(this));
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
        getLogger().info("CHUROS SMP desactive.");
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
