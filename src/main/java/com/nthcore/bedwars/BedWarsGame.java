package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Partie BedWars complete : lobby, equipes, generateurs, lits, respawn,
 * elimination, victoire et restauration de la map. Toutes les operations
 * Bukkit restent sur le thread principal.
 */
public final class BedWarsGame implements Listener {

    private enum State {
        IDLE, WAITING, COUNTDOWN, RUNNING, ENDING
    }

    private final NTHCore plugin;
    private final List<Arena> arenaChoices;
    private final BedWarsStatsDao statsDao;
    private Arena arena;
    private final Map<UUID, Integer> arenaVotes = new HashMap<>();
    private final Map<UUID, BedWarsPlayer> players = new LinkedHashMap<>();
    private final EnumMap<TeamColor, TeamUpgrades> teamUpgrades = new EnumMap<>(TeamColor.class);
    private final Set<UUID> respawning = new HashSet<>();
    private final Map<TeamColor, Set<Location>> bedBlocks = new EnumMap<>(TeamColor.class);
    private final Map<TeamColor, Boolean> bedAlive = new EnumMap<>(TeamColor.class);
    private final Map<Location, BlockData> changedBlocks = new HashMap<>();
    private final List<Generator> generators = new ArrayList<>();
    private final Map<UUID, Saved> offline = new HashMap<>();
    private final Map<UUID, Long> offlineSince = new HashMap<>();
    private final Map<UUID, BedWarsPlayer> pendingRespawnRestore = new HashMap<>();
    private final List<UUID> merchants = new ArrayList<>();
    private static final String MERCHANT_TAG = "nthcore_shard_merchant";
    private static final String SHOP_TAG = "nthcore_bw_shop";
    private static final String UPGRADE_TAG = "nthcore_bw_upgrade";
    private static final Set<String> ALLOWED_COMMANDS = Set.of(
            "bw", "bedwars", "msg", "mp", "tell", "w", "reply", "r", "ignore", "report");

    /** Etat d'un joueur deconnecte en pleine partie, conserve pour son retour. */
    private record Saved(ItemStack[] contents, ItemStack[] armor, ItemStack offhand, int level, float exp,
                         double health, int food, GameMode mode) {

        static Saved of(Player player) {
            return new Saved(copy(player.getInventory().getContents()),
                    copy(player.getInventory().getArmorContents()),
                    copy(player.getInventory().getItemInOffHand()),
                    player.getLevel(), player.getExp(), player.getHealth(), player.getFoodLevel(),
                    player.getGameMode());
        }

        void apply(Player player) {
            player.getInventory().setContents(copy(contents));
            player.getInventory().setArmorContents(copy(armor));
            player.getInventory().setItemInOffHand(copy(offhand));
            player.setLevel(level);
            player.setExp(exp);
            player.setGameMode(mode);
            player.setFireTicks(0);
            player.setFoodLevel(Math.max(1, food));
            var attribute = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            double max = attribute == null ? 20D : attribute.getValue();
            player.setHealth(Math.min(max, Math.max(1D, health)));
        }
    }

    private State state = State.IDLE;
    private int countdown;
    private BukkitTask countdownTask;
    private BukkitTask generatorTask;
    private BukkitTask scoreboardTask;
    private BukkitTask healTask;
    private boolean fastMode;
    private boolean fourVfour;
    private BedWarsCustomItems customItems;

    public BedWarsGame(NTHCore plugin, Arena arena) {
        this(plugin, arena, List.of(arena));
    }

    public BedWarsGame(NTHCore plugin, Arena arena, List<Arena> arenaChoices) {
        this.plugin = plugin;
        this.arena = arena;
        this.arenaChoices = arenaChoices == null || arenaChoices.isEmpty()
                ? List.of(arena) : List.copyOf(arenaChoices);
        this.statsDao = new BedWarsStatsDao(plugin.db());
        for (TeamColor team : TeamColor.values()) {
            bedAlive.put(team, true);
            bedBlocks.put(team, new HashSet<>());
            teamUpgrades.put(team, new TeamUpgrades());
        }
    }

    public Arena arena() {
        return arena;
    }

    public String stateName() {
        return switch (state) {
            case WAITING -> "attente";
            case COUNTDOWN -> "compte a rebours";
            case RUNNING -> "en jeu";
            case ENDING -> "fin";
            default -> "inactif";
        };
    }

    public int playerCount() {
        return players.size();
    }

    public boolean isPlaying(Player player) {
        BedWarsPlayer bp = players.get(player.getUniqueId());
        return state == State.RUNNING && bp != null && bp.alive() && !respawning.contains(player.getUniqueId());
    }

    public BedWarsCustomItems customItems() {
        return customItems;
    }

    public void setCustomItems(BedWarsCustomItems customItems) {
        this.customItems = customItems;
    }

    public boolean isFastMode() {
        return fastMode;
    }

    public boolean isFourVfour() {
        return fourVfour;
    }

    public void setFastMode(boolean fastMode) {
        this.fastMode = fastMode;
    }

    public void setFourVfour(boolean fourVfour) {
        this.fourVfour = fourVfour;
    }

    public boolean isRunning() {
        return state == State.RUNNING;
    }

    // ------------------------------------------------------------- lobby

    public void join(Player player) {
        UUID uuid = player.getUniqueId();
        if (state == State.RUNNING && players.containsKey(uuid) && offline.containsKey(uuid)) {
            rejoin(player, players.get(uuid));
            return;
        }
        if (players.containsKey(uuid)) {
            plugin.msg().send(player, "bw.already");
            return;
        }
        if (state == State.RUNNING || state == State.ENDING) {
            plugin.msg().send(player, "bw.already");
            return;
        }
        if (!arena.complete()) {
            plugin.msg().send(player, "bw.no-arena");
            return;
        }
        int max = Math.max(2, plugin.cfg().get("bedwars").integer("max-players", 8));
        if (players.size() >= max) {
            plugin.msg().send(player, "bw.full", "count", max);
            return;
        }
        BedWarsPlayer bp = new BedWarsPlayer(uuid, player.getName(), player.getScoreboard(),
                player.getLocation(), player.getGameMode(), player.getAllowFlight(), player.isFlying());
        players.put(uuid, bp);
        // Anti-dupe : l'inventaire est vide des l'entree en BedWars, aucun stuff n'est conserve.
        clearInventory(player);
        player.teleport(arena.lobby());
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setFireTicks(0);
        player.setHealth(maxHealth(player));
        player.setFoodLevel(20);
        BedWarsScoreboard.waiting(player, players.size(), minPlayers(), countdown);
        plugin.msg().send(player, "bw.joined");
        broadcastRaw("&b" + player.getName() + " &7a rejoint la partie &8(" + players.size() + "/" + max + ")");
        if (state == State.WAITING || state == State.IDLE) {
            state = State.WAITING;
            if (players.size() >= minPlayers()) {
                startCountdown();
            }
        } else {
            updateWaitingBoards();
        }
    }

    /** Retour d'un joueur deconnecte en pleine partie : il retrouve son stuff. */
    private void rejoin(Player player, BedWarsPlayer bp) {
        Saved saved = offline.remove(player.getUniqueId());
        if (saved == null) {
            return;
        }
        saved.apply(player);
        respawning.remove(player.getUniqueId());
        offlineSince.remove(player.getUniqueId());
        pendingRespawnRestore.remove(player.getUniqueId());
        if (bp.eliminated() || bp.team() == null) {
            player.setGameMode(GameMode.SPECTATOR);
            if (arena.spectator() != null) {
                player.teleport(arena.spectator());
            }
            giveSpectatorCompass(player);
        } else {
            // Un joueur deconnecte pendant son respawn ne doit pas rester spectateur.
            player.setGameMode(GameMode.SURVIVAL);
            Location spawn = arena.spawn(bp.team());
            if (spawn != null) {
                player.teleport(spawn);
            }
            int items = 0;
            for (ItemStack stack : player.getInventory().getContents()) {
                if (stack != null && !stack.getType().isAir()) {
                    items++;
                }
            }
            if (items == 0) {
                giveKit(player, bp.team());
            }
            BedWarsScoreboard.game(player, bp.team(), bedAlive.getOrDefault(bp.team(), true),
                    bp.kills(), activeTeams(), alivePlayers(), maxTeams());
        }
        plugin.msg().sendRaw(player, plugin.msg().prefix()
                + "&aTu as retrouve ta partie BedWars avec ton stuff !");
        broadcastRaw("&a" + player.getName() + " &7est revenu dans la partie avec son stuff.");
    }

    public void leave(Player player) {
        BedWarsPlayer bp = players.remove(player.getUniqueId());
        if (bp == null) {
            plugin.msg().send(player, "bw.not-in-game");
            return;
        }
        respawning.remove(player.getUniqueId());
        offlineSince.remove(player.getUniqueId());
        arenaVotes.remove(player.getUniqueId());
        if (state == State.RUNNING && bp.alive()) {
            broadcastRaw("&c" + player.getName() + " &7a quitte la partie.");
        }
        restoreOrDefer(player, bp);
        plugin.msg().send(player, "bw.left");
        if (state == State.COUNTDOWN && players.size() < minPlayers()) {
            cancelCountdown();
            state = State.WAITING;
            updateWaitingBoards();
        }
        if (state == State.RUNNING) {
            checkWin();
        }
        if (players.isEmpty() && state != State.RUNNING) {
            state = State.WAITING;
        }
    }

    public void forceStart(Player admin) {
        if (state != State.WAITING && state != State.COUNTDOWN) {
            plugin.msg().send(admin, "bw.already");
            return;
        }
        if (players.size() < minPlayers() || !arena.complete()) {
            plugin.msg().send(admin, "bw.setup-incomplete");
            return;
        }
        cancelCountdown();
        startGame();
    }

    public void stop(Player admin) {
        if (players.isEmpty() && state != State.RUNNING) {
            plugin.msg().send(admin, "bw.not-in-game");
            return;
        }
        broadcast("bw.stopped");
        endGame(null);
    }

    public void info(org.bukkit.command.CommandSender sender) {
        List<String> missing = arena.missing();
        plugin.msg().sendRaw(sender, plugin.msg().prefix() + "&e&lBedWars &8- &7" + stateName());
        plugin.msg().sendRaw(sender, "&7Joueurs : &f" + players.size() + "&7/&f"
                + Math.max(2, plugin.cfg().get("bedwars").integer("max-players", 8)));
        plugin.msg().sendRaw(sender, "&7Equipes : " + teamSummary());
        plugin.msg().sendRaw(sender, "&7Arènes : &f" + arenaChoices.size()
                + (arenaChoices.size() > 1 ? " &8| &7Vote : &f/bw vote" : ""));
        plugin.msg().sendRaw(sender, "&7Mode rapide : " + (fastMode ? "&aactif" : "&7inactif")
                + " &8| &7Format : &f" + (fourVfour ? "4v4 (2 equipes)" : "4 equipes"));
        plugin.msg().sendRaw(sender, missing.isEmpty()
                ? "&7Arene : &aconfiguree"
                : "&7Arene : &c" + String.join(", ", missing) + " &8| &f/bw generate");
    }

    // ------------------------------------------------------------- demarrage

    private int minPlayers() {
        return Math.max(2, plugin.cfg().get("bedwars").integer("min-players", 2));
    }

    private int maxPerTeam() {
        if (fourVfour) {
            return 4;
        }
        int max = Math.max(2, plugin.cfg().get("bedwars").integer("max-players", 8));
        return Math.max(1, (int) Math.ceil(max / 4.0D));
    }

    private List<TeamColor> activeTeamColors() {
        return fourVfour ? List.of(TeamColor.RED, TeamColor.BLUE) : List.of(TeamColor.values());
    }

    private int maxTeams() {
        return fourVfour ? 2 : TeamColor.values().length;
    }

    private int countdownSeconds() {
        int base = Math.max(5, plugin.cfg().get("bedwars").integer("countdown", 30));
        return fastMode ? Math.max(5, base / 2) : base;
    }

    private int respawnSeconds(TeamColor team) {
        int base = Math.max(1, plugin.cfg().get("bedwars").integer("respawn-seconds", 5));
        return Math.max(1, base - level(team, TeamUpgrade.RESPAWN));
    }

    private void startCountdown() {
        if (state == State.COUNTDOWN || state == State.RUNNING) {
            return;
        }
        state = State.COUNTDOWN;
        countdown = countdownSeconds();
        broadcast("bw.countdown", "time", countdown + "s");
        updateWaitingBoards();
        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (state != State.COUNTDOWN) {
                return;
            }
            if (players.size() < minPlayers()) {
                cancelCountdown();
                state = State.WAITING;
                broadcastRaw("&cPas assez de joueurs, compte a rebours annule.");
                updateWaitingBoards();
                return;
            }
            countdown--;
            updateWaitingBoards();
            if (countdown <= 0) {
                cancelCountdown();
                startGame();
                return;
            }
            if (countdown <= 5 || countdown % 10 == 0) {
                broadcast("bw.countdown", "time", countdown + "s");
                for (UUID uuid : players.keySet()) {
                    Player player = Bukkit.getPlayer(uuid);
                    if (player != null) {
                        Fx.actionBar(player, "&eDepart dans &f" + countdown + "s");
                    }
                }
            }
        }, 20L, 20L);
    }

    public void vote(Player player, int choice) {
        if (!players.containsKey(player.getUniqueId())) {
            plugin.msg().send(player, "bw.not-in-game");
            return;
        }
        if (arenaChoices.size() < 2) {
            plugin.msg().send(player, "bw.vote-unavailable");
            return;
        }
        if (state != State.WAITING && state != State.COUNTDOWN) {
            plugin.msg().send(player, "bw.vote-closed");
            return;
        }
        if (choice < 1 || choice > arenaChoices.size()) {
            plugin.msg().send(player, "general.usage", "usage",
                    "/bw vote <1-" + arenaChoices.size() + ">");
            return;
        }
        arenaVotes.put(player.getUniqueId(), choice - 1);
        broadcastRaw("&e" + player.getName() + " &7vote pour l'arène &f" + choice + "&7.");
        plugin.msg().send(player, "bw.vote-cast", "arena", choice);
    }

    /** 113 : menu de vote avec apercu des arenes. */
    public void openVote(Player player) {
        if (!players.containsKey(player.getUniqueId())) {
            plugin.msg().send(player, "bw.not-in-game");
            return;
        }
        if (arenaChoices.size() < 2) {
            plugin.msg().send(player, "bw.vote-unavailable");
            return;
        }
        if (state != State.WAITING && state != State.COUNTDOWN) {
            plugin.msg().send(player, "bw.vote-closed");
            return;
        }
        new BedWarsVoteGui(plugin, player, this).open();
    }

    public int arenaChoiceCount() {
        return arenaChoices.size();
    }

    public Arena arenaChoice(int index) {
        return index >= 0 && index < arenaChoices.size() ? arenaChoices.get(index) : null;
    }

    public int voteCount(int index) {
        int count = 0;
        for (int vote : arenaVotes.values()) {
            if (vote == index) {
                count++;
            }
        }
        return count;
    }

    private void selectArena() {
        if (arenaChoices.size() < 2 || arenaVotes.isEmpty()) {
            return;
        }
        int[] counts = new int[arenaChoices.size()];
        for (int index : arenaVotes.values()) {
            if (index >= 0 && index < counts.length) {
                counts[index]++;
            }
        }
        // Meilleure arene votee parmi celles qui sont completes.
        int best = -1;
        for (int i = 0; i < counts.length; i++) {
            Arena candidate = arenaChoices.get(i);
            if (candidate == null || !candidate.complete()) {
                continue;
            }
            if (best < 0 || counts[i] > counts[best]) {
                best = i;
            }
        }
        if (best >= 0) {
            arena = arenaChoices.get(best);
            broadcastRaw("&aArène sélectionnée : &f" + (best + 1) + "&a.");
        }
    }

    private void cancelCountdown() {
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }
        countdown = 0;
    }

    private void startGame() {
        if (state == State.RUNNING || state == State.ENDING
                || players.size() < minPlayers() || !arena.complete()) {
            return;
        }
        cancelCountdown();
        selectArena();
        state = State.RUNNING;
        resetUpgrades();
        initBeds();
        assignTeams();
        for (BedWarsPlayer bp : players.values()) {
            Player player = Bukkit.getPlayer(bp.uuid());
            if (player == null) {
                continue;
            }
            prepare(player, bp);
        }
        startGenerators();
        spawnMerchants();
        startHealing();
        scoreboardTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickGame, 20L, 20L);
        broadcast("bw.started");
        for (BedWarsPlayer bp : players.values()) {
            Player player = Bukkit.getPlayer(bp.uuid());
            if (player != null) {
                plugin.msg().send(player, "bw.team", "team", bp.team().display());
                Fx.title(player, "&e&lBED WARS", "&7Bonne chance !", 0, 40, 10);
            }
        }
        updateGameBoards();
    }

    private void assignTeams() {
        Map<TeamColor, Integer> counts = new EnumMap<>(TeamColor.class);
        for (TeamColor team : activeTeamColors()) {
            counts.put(team, 0);
        }
        List<BedWarsPlayer> list = new ArrayList<>(players.values());
        for (BedWarsPlayer bp : list) {
            TeamColor best = null;
            int bestCount = Integer.MAX_VALUE;
            for (TeamColor team : activeTeamColors()) {
                int count = counts.getOrDefault(team, 0);
                if (count < maxPerTeam() && count < bestCount) {
                    best = team;
                    bestCount = count;
                }
            }
            if (best == null) {
                best = TeamColor.RED;
            }
            bp.team(best);
            counts.put(best, counts.getOrDefault(best, 0) + 1);
        }
    }

    private void prepare(Player player, BedWarsPlayer bp) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setItemInOffHand(null);
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setFireTicks(0);
        player.setHealth(maxHealth(player));
        player.setFoodLevel(20);
        player.setSaturation(5F);
        giveKit(player, bp.team());
        Location spawn = arena.spawn(bp.team());
        if (spawn != null) {
            player.teleport(spawn);
        }
        bp.alive(true);
        BedWarsScoreboard.game(player, bp.team(), bedAlive.get(bp.team()), bp.kills(),
                activeTeams(), alivePlayers(), maxTeams());
    }

    private void giveKit(Player player, TeamColor team) {
        int armor = level(team, TeamUpgrade.ARMOR);
        int sword = level(team, TeamUpgrade.SWORD);
        int pickaxe = level(team, TeamUpgrade.PICKAXE);
        player.getInventory().setHelmet(enchant(leather(Material.LEATHER_HELMET, team),
                Enchantment.PROTECTION, armor));
        player.getInventory().setChestplate(enchant(leather(Material.LEATHER_CHESTPLATE, team),
                Enchantment.PROTECTION, armor));
        player.getInventory().setLeggings(enchant(leather(Material.LEATHER_LEGGINGS, team),
                Enchantment.PROTECTION, armor));
        player.getInventory().setBoots(enchant(leather(Material.LEATHER_BOOTS, team),
                Enchantment.PROTECTION, armor));
        player.getInventory().addItem(enchant(new ItemStack(Material.WOODEN_SWORD),
                Enchantment.SHARPNESS, sword));
        player.getInventory().addItem(enchant(new ItemStack(Material.WOODEN_PICKAXE),
                Enchantment.EFFICIENCY, pickaxe));
    }

    private ItemStack leather(Material material, TeamColor team) {
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(team.leather());
            meta.setUnbreakable(true);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack enchant(ItemStack item, Enchantment enchantment, int level) {
        if (item == null || level <= 0) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addEnchant(enchantment, level, true);
            item.setItemMeta(meta);
        }
        return item;
    }

    private int level(TeamColor team, TeamUpgrade upgrade) {
        TeamUpgrades state = teamUpgrades.get(team);
        return state == null ? 0 : state.level(upgrade);
    }

    /** Met à jour l'équipement déjà porté après un achat d'amélioration. */
    private void refreshGear(Player player, TeamColor team) {
        int armor = level(team, TeamUpgrade.ARMOR);
        int sword = level(team, TeamUpgrade.SWORD);
        int pickaxe = level(team, TeamUpgrade.PICKAXE);
        ItemStack[] armorContents = player.getInventory().getArmorContents();
        for (int i = 0; i < armorContents.length; i++) {
            ItemStack item = armorContents[i];
            if (item == null || !item.getType().name().startsWith("LEATHER_")) {
                continue;
            }
            armorContents[i] = enchant(item, Enchantment.PROTECTION, armor);
        }
        player.getInventory().setArmorContents(armorContents);
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || slot >= 36) {
                continue;
            }
            String name = item.getType().name();
            if (name.endsWith("_SWORD")) {
                contents[slot] = enchant(item, Enchantment.SHARPNESS, sword);
            } else if (name.endsWith("_PICKAXE")) {
                contents[slot] = enchant(item, Enchantment.EFFICIENCY, pickaxe);
            }
        }
        player.getInventory().setContents(contents);
    }

    // ------------------------------------------------------------- ameliorations

    public TeamColor teamOf(Player player) {
        BedWarsPlayer bp = players.get(player.getUniqueId());
        return bp == null ? null : bp.team();
    }

    public TeamUpgrades upgradesFor(Player player) {
        TeamColor team = teamOf(player);
        return team == null ? null : teamUpgrades.get(team);
    }

    public boolean buyUpgrade(Player player, TeamUpgrade upgrade) {
        if (!isPlaying(player)) {
            plugin.msg().send(player, "bw.not-in-game");
            return false;
        }
        BedWarsPlayer bp = players.get(player.getUniqueId());
        TeamUpgrades state = bp == null || bp.team() == null ? null : teamUpgrades.get(bp.team());
        if (state == null) {
            return false;
        }
        int current = state.level(upgrade);
        if (current >= upgrade.maxLevel()) {
            plugin.msg().send(player, "bw.upgrade-max", "upgrade", upgrade.label());
            return false;
        }
        int price = upgrade.cost(current);
        if (Items.count(player, upgrade.currency()) < price) {
            plugin.msg().send(player, "bw.upgrade-no-resources",
                    "upgrade", upgrade.label(), "price", price,
                    "currency", Text.niceMaterial(upgrade.currency().name()));
            Fx.error(player);
            return false;
        }
        if (!Items.remove(player, upgrade.currency(), price)) {
            return false;
        }
        state.upgrade(upgrade);
        switch (upgrade) {
            case FORGE -> startGenerators();
            case HEAL -> startHealing();
            default -> refreshTeamGear(bp.team());
        }
        plugin.msg().send(player, "bw.upgrade-bought",
                "upgrade", upgrade.label(), "level", state.level(upgrade));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7F, 1.3F);
        return true;
    }

    public boolean buyTrap(Player player, TrapType trap) {
        if (!isPlaying(player)) {
            plugin.msg().send(player, "bw.not-in-game");
            return false;
        }
        BedWarsPlayer bp = players.get(player.getUniqueId());
        TeamUpgrades state = bp == null || bp.team() == null ? null : teamUpgrades.get(bp.team());
        if (state == null) {
            return false;
        }
        if (state.hasTrap(trap)) {
            plugin.msg().send(player, "bw.trap-owned", "trap", trap.label());
            return false;
        }
        if (Items.count(player, trap.currency()) < trap.cost()) {
            plugin.msg().send(player, "bw.upgrade-no-resources",
                    "upgrade", trap.label(), "price", trap.cost(),
                    "currency", Text.niceMaterial(trap.currency().name()));
            Fx.error(player);
            return false;
        }
        if (!Items.remove(player, trap.currency(), trap.cost())) {
            return false;
        }
        state.addTrap(trap);
        plugin.msg().send(player, "bw.trap-bought", "trap", trap.label());
        player.playSound(player.getLocation(), Sound.BLOCK_BELL_USE, 0.7F, 1.2F);
        return true;
    }

    private void refreshTeamGear(TeamColor team) {
        for (BedWarsPlayer bp : players.values()) {
            if (bp.team() != team) {
                continue;
            }
            Player player = Bukkit.getPlayer(bp.uuid());
            if (player != null && bp.alive()) {
                refreshGear(player, team);
            }
        }
    }

    private void resetUpgrades() {
        for (TeamUpgrades state : teamUpgrades.values()) {
            state.clear();
        }
    }

    private void startHealing() {
        if (healTask != null) {
            healTask.cancel();
            healTask = null;
        }
        healTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickHealing, 40L, 40L);
    }

    private void tickHealing() {
        if (state != State.RUNNING) {
            return;
        }
        for (BedWarsPlayer bp : players.values()) {
            if (bp.team() == null || bp.eliminated()) {
                continue;
            }
            int level = level(bp.team(), TeamUpgrade.HEAL);
            if (level <= 0) {
                continue;
            }
            Player player = Bukkit.getPlayer(bp.uuid());
            Location spawn = arena.spawn(bp.team());
            if (player == null || spawn == null || !player.getWorld().equals(spawn.getWorld())
                    || player.getLocation().distanceSquared(spawn) > 144D) {
                continue;
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,
                    80, level - 1, true, false));
        }
    }

    // ------------------------------------------------------------- lits

    private void initBeds() {
        bedBlocks.clear();
        for (TeamColor team : TeamColor.values()) {
            Set<Location> blocks = new HashSet<>();
            Location center = arena.bed(team);
            if (center != null && center.getWorld() != null) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dy = -2; dy <= 2; dy++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            Block block = center.getWorld().getBlockAt(
                                    center.getBlockX() + dx, center.getBlockY() + dy, center.getBlockZ() + dz);
                            if (isBed(block.getType())) {
                                blocks.add(block.getLocation());
                            }
                        }
                    }
                }
                if (blocks.isEmpty() && isBed(center.getBlock().getType())) {
                    blocks.add(center.getBlock().getLocation());
                }
                if (blocks.isEmpty()) {
                    blocks.add(center.toBlockLocation());
                }
            }
            bedBlocks.put(team, blocks);
            bedAlive.put(team, true);
        }
    }

    private boolean isBed(Material material) {
        return material != null && material.name().endsWith("_BED");
    }

    private TeamColor bedOwner(Location location) {
        for (Map.Entry<TeamColor, Set<Location>> entry : bedBlocks.entrySet()) {
            if (entry.getValue().contains(location)) {
                return entry.getKey();
            }
        }
        return null;
    }

    // ------------------------------------------------------------- generateurs

    private void startGenerators() {
        generators.clear();
        for (TeamColor team : TeamColor.values()) {
            if (teamPlayers(team).isEmpty()) {
                continue;
            }
            int forge = level(team, TeamUpgrade.FORGE);
            Location iron = arena.teamGenerator(team, Material.IRON_INGOT);
            Location gold = arena.teamGenerator(team, Material.GOLD_INGOT);
            if (iron == null) {
                iron = arena.spawn(team);
            }
            if (gold == null) {
                gold = arena.spawn(team);
            }
            if (iron != null) {
                int interval = Math.max(5, 30 - forge * 5);
                generators.add(new Generator(iron, Material.IRON_INGOT,
                        fastMode ? Math.max(5, interval / 2) : interval));
            }
            if (gold != null) {
                int interval = Math.max(10, 120 - forge * 15);
                generators.add(new Generator(gold, Material.GOLD_INGOT,
                        fastMode ? Math.max(10, interval / 2) : interval));
            }
        }
        Location diamond = arena.midGenerator(Material.DIAMOND);
        Location emerald = arena.midGenerator(Material.EMERALD);
        if (diamond != null) {
            generators.add(new Generator(diamond, Material.DIAMOND, fastMode ? 150 : 300));
        }
        if (emerald != null) {
            generators.add(new Generator(emerald, Material.EMERALD, fastMode ? 300 : 600));
        }
        if (generatorTask != null) {
            generatorTask.cancel();
        }
        generatorTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickGenerators, 5L, 5L);
    }

    private void tickGenerators() {
        if (state != State.RUNNING) {
            return;
        }
        for (Generator generator : generators) {
            if (!generator.tick()) {
                continue;
            }
            Location location = generator.location();
            World world = location.getWorld();
            if (world == null) {
                continue;
            }
            long nearby = world.getNearbyEntities(location, 4D, 4D, 4D, entity -> entity instanceof Item).size();
            if (nearby >= 48) {
                continue;
            }
            world.dropItemNaturally(location, new ItemStack(generator.resource()));
        }
    }

    // ------------------------------------------------------------- evenements

    @EventHandler(priority = EventPriority.HIGH)
    public void onFriendlyFire(EntityDamageByEntityEvent event) {
        if (state != State.RUNNING || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = event.getDamager() instanceof Player player
                ? player
                : event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter ? shooter : null;
        if (attacker == null) {
            return;
        }
        BedWarsPlayer victimBp = players.get(victim.getUniqueId());
        BedWarsPlayer attackerBp = players.get(attacker.getUniqueId());
        if (victimBp != null && attackerBp != null && victimBp.team() != null
                && victimBp.team() == attackerBp.team()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!isPlaying(player)) {
            return;
        }
        if (isBed(event.getBlockPlaced().getType())) {
            event.setCancelled(true);
            return;
        }
        if (!arena.inside(event.getBlock().getLocation())) {
            event.setCancelled(true);
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cTu ne peux pas construire en dehors de l'arene.");
            return;
        }
        // Memoriser l'etat AVANT la pose (souvent de l'air) pour que le reset
        // de fin de partie supprime bien les constructions des joueurs.
        changedBlocks.putIfAbsent(event.getBlock().getLocation(),
                event.getBlockReplacedState().getBlockData());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!isPlaying(player)) {
            return;
        }
        Block block = event.getBlock();
        if (!arena.inside(block.getLocation())) {
            event.setCancelled(true);
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cTu ne peux pas casser en dehors de l'arene.");
            return;
        }
        BedWarsPlayer bp = players.get(player.getUniqueId());
        if (isBed(block.getType())) {
            TeamColor owner = bedOwner(block.getLocation());
            if (owner != null) {
                // Le lit d'une equipe absente ne doit pas etre cassable ni rapporter de statistique.
                if (teamPlayers(owner).isEmpty()) {
                    event.setCancelled(true);
                    return;
                }
                if (owner == bp.team()) {
                    event.setCancelled(true);
                    plugin.msg().send(player, "bw.bed-protected");
                    return;
                }
                if (Boolean.FALSE.equals(bedAlive.get(owner))) {
                    return;
                }
                record(block);
                for (Location location : bedBlocks.get(owner)) {
                    Block bedPart = location.getBlock();
                    if (isBed(bedPart.getType())) {
                        record(bedPart);
                        if (!bedPart.getLocation().equals(block.getLocation())) {
                            bedPart.setBlockData(Material.AIR.createBlockData(), false);
                        }
                    }
                }
                bedAlive.put(owner, false);
                bp.addBed();
                event.setDropItems(false);
                broadcast("bw.bed-broken", "team", owner.display());
                for (UUID uuid : players.keySet()) {
                    Player online = Bukkit.getPlayer(uuid);
                    if (online != null) {
                        online.playSound(online.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6F, 1.2F);
                    }
                }
                return;
            }
        }
        record(block);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onExplode(EntityExplodeEvent event) {
        if (state != State.RUNNING) {
            return;
        }
        // Les lits sont proteges des explosions et rien ne doit casser hors arene.
        event.blockList().removeIf(block -> isBed(block.getType()) || !arena.inside(block.getLocation()));
        for (Block block : event.blockList()) {
            record(block);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        BedWarsPlayer bp = players.get(player.getUniqueId());
        if (bp == null || state != State.RUNNING) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        bp.addDeath();
        Player killer = player.getKiller();
        if (killer != null) {
            BedWarsPlayer killerBp = players.get(killer.getUniqueId());
            if (killerBp != null && killerBp.team() != bp.team()) {
                killerBp.addKill();
            }
        }
        if (!bedAlive.getOrDefault(bp.team(), true)) {
            eliminate(player, bp);
            return;
        }
        respawning.add(player.getUniqueId());
        plugin.msg().send(player, "bw.respawn", "time", respawnSeconds(bp.team()) + "s");
        BedWarsScoreboard.game(player, bp.team(), true, bp.kills(), activeTeams(), alivePlayers(), maxTeams());
        plugin.later(() -> {
            if (player.isOnline() && state == State.RUNNING && players.containsKey(player.getUniqueId())) {
                player.spigot().respawn();
            }
        }, 1L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        BedWarsPlayer pending = pendingRespawnRestore.remove(player.getUniqueId());
        if (pending != null) {
            // Fin de partie ou sortie pendant que le joueur etait mort : le respawn
            // vanilla doit d'abord avoir lieu, puis on restaure son etat.
            Location target = pending.previousLocation() != null && pending.previousLocation().getWorld() != null
                    ? pending.previousLocation() : arena.lobby();
            if (target != null) {
                event.setRespawnLocation(target);
            }
            plugin.later(() -> {
                if (player.isOnline()) {
                    restore(player, pending);
                }
            }, 1L);
            return;
        }
        BedWarsPlayer bp = players.get(player.getUniqueId());
        if (bp == null || state != State.RUNNING) {
            return;
        }
        Location spawn = bp.eliminated() ? arena.spectator() : arena.spawn(bp.team());
        if (spawn != null) {
            event.setRespawnLocation(spawn);
        }
        if (bp.eliminated()) {
            player.setGameMode(GameMode.SPECTATOR);
            giveSpectatorCompass(player);
            return;
        }
        player.setGameMode(GameMode.SPECTATOR);
        int seconds = respawnSeconds(bp.team());
        plugin.later(() -> {
            if (!player.isOnline() || state != State.RUNNING
                    || !players.containsKey(player.getUniqueId()) || bp.eliminated()) {
                return;
            }
            player.setGameMode(GameMode.SURVIVAL);
            player.getInventory().clear();
            player.getInventory().setArmorContents(null);
            giveKit(player, bp.team());
            Location target = arena.spawn(bp.team());
            if (target != null) {
                player.teleport(target);
            }
            player.setHealth(maxHealth(player));
            player.setFoodLevel(20);
            player.setFireTicks(0);
            respawning.remove(player.getUniqueId());
            plugin.msg().send(player, "bw.respawn", "time", "0s");
        }, seconds * 20L);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (state != State.RUNNING || !event.hasChangedPosition()) {
            return;
        }
        Player player = event.getPlayer();
        BedWarsPlayer bp = players.get(player.getUniqueId());
        if (bp == null || bp.eliminated() || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        handleTraps(player);
        // La map generee flotte au-dessus du sol plat du monde : on tue bien
        // avant d'atteindre ce sol, pour conserver un vrai vide BedWars.
        double voidY = arena.pos1() != null
                ? arena.pos1().getY() - 8D
                : event.getTo().getWorld().getMinHeight() - 3D;
        if (event.getTo().getY() < voidY) {
            player.setHealth(0);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        arenaVotes.remove(uuid);
        BedWarsPlayer bp = players.get(uuid);
        if (bp == null) {
            return;
        }
        if (state == State.RUNNING && bp.team() != null) {
            // Partie en cours : on garde son stuff et son etat pour son retour.
            offline.put(uuid, Saved.of(player));
            offlineSince.put(uuid, System.currentTimeMillis());
            // Anti-dupe : l'inventaire enregistre sur disque est vide pendant l'absence.
            clearInventory(player);
            respawning.remove(uuid);
            broadcastRaw("&e" + player.getName()
                    + " &7s'est deconnecte : son stuff est conserve jusqu'a son retour.");
            return;
        }
        players.remove(uuid);
        respawning.remove(uuid);
        offlineSince.remove(uuid);
        restore(player, bp);
        if (state == State.COUNTDOWN && players.size() < minPlayers()) {
            cancelCountdown();
            state = State.WAITING;
            broadcastRaw("&cPas assez de joueurs, compte a rebours annule.");
            updateWaitingBoards();
        }
        if (state == State.RUNNING) {
            checkWin();
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (state != State.RUNNING || !plugin.cfg().get("bedwars").bool("block-commands", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (!players.containsKey(player.getUniqueId())) {
            return;
        }
        String message = event.getMessage().trim();
        if (!message.startsWith("/")) {
            return;
        }
        String label = message.substring(1).split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        int namespace = label.indexOf(':');
        if (namespace >= 0) {
            label = label.substring(namespace + 1);
        }
        if (ALLOWED_COMMANDS.contains(label)) {
            return;
        }
        event.setCancelled(true);
        plugin.msg().send(player, "bw.no-commands");
    }

    // ------------------------------------------------------- marchand de shards

    private void spawnMerchants() {
        removeMerchants();
        if (arena.lobby() != null) {
            spawnVillagers(arena.lobby());
        }
        for (TeamColor team : TeamColor.values()) {
            if (teamPlayers(team).isEmpty()) {
                continue;
            }
            Location spawn = arena.spawn(team);
            if (spawn != null) {
                spawnVillagers(spawn);
            }
        }
    }

    /** Place les trois villageois (shards, boutique, ameliorations) autour d'un point. */
    private void spawnVillagers(Location base) {
        spawnMerchant(base.clone().add(1.5, 0, 0.5), MERCHANT_TAG, "&e&lMarchand de Shards");
        spawnMerchant(base.clone().add(-1.5, 0, 0.5), SHOP_TAG, "&a&lMarchand");
        spawnMerchant(base.clone().add(0.5, 0, -1.5), UPGRADE_TAG, "&b&lAmeliorations");
    }

    private void spawnMerchant(Location base, String tag, String name) {
        if (base.getWorld() == null) {
            return;
        }
        Location spot = base.clone();
        for (int i = 0; i < 4 && !spot.getBlock().isPassable(); i++) {
            spot.add(1, 0, 0);
        }
        if (!spot.getBlock().isPassable()) {
            return;
        }
        Entity entity = spot.getWorld().spawnEntity(spot, EntityType.VILLAGER);
        if (entity instanceof Villager villager) {
            villager.setAI(false);
            villager.setInvulnerable(true);
            villager.setSilent(true);
            villager.setPersistent(true);
            villager.setCustomName(Text.color(name));
            villager.setCustomNameVisible(true);
            villager.addScoreboardTag(tag);
            merchants.add(villager.getUniqueId());
        } else {
            entity.remove();
        }
    }

    private void removeMerchants() {
        for (UUID uuid : merchants) {
            Entity entity = Bukkit.getEntity(uuid);
            if (entity != null) {
                entity.remove();
            }
        }
        merchants.clear();
        // Nettoie aussi d'eventuels villageois restants apres un arret brutal.
        if (arena.lobby() != null) {
            purgeMerchantTags(arena.lobby());
        }
        for (TeamColor team : TeamColor.values()) {
            Location spawn = arena.spawn(team);
            if (spawn != null) {
                purgeMerchantTags(spawn);
            }
        }
    }

    private void purgeMerchantTags(Location center) {
        if (center.getWorld() == null) {
            return;
        }
        for (Entity entity : center.getWorld().getNearbyEntities(center, 12D, 12D, 12D)) {
            Set<String> tags = entity.getScoreboardTags();
            if (tags.contains(MERCHANT_TAG) || tags.contains(SHOP_TAG) || tags.contains(UPGRADE_TAG)) {
                entity.remove();
            }
        }
    }

    @EventHandler
    public void onMerchantInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        java.util.Set<String> tags = event.getRightClicked().getScoreboardTags();
        boolean shard = tags.contains(MERCHANT_TAG);
        boolean shop = tags.contains(SHOP_TAG);
        boolean upgrade = tags.contains(UPGRADE_TAG);
        if (!shard && !shop && !upgrade) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!players.containsKey(player.getUniqueId())) {
            return;
        }
        if (shard) {
            com.nthcore.shards.ShardsModule shards = plugin.modules()
                    .get("shards", com.nthcore.shards.ShardsModule.class);
            if (shards != null) {
                shards.openShop(player);
            }
            return;
        }
        if (!isPlaying(player)) {
            plugin.msg().send(player, "bw.not-in-game");
            return;
        }
        if (shop) {
            new ShopGui(plugin, player, this).open();
        } else {
            new UpgradeGui(plugin, player, this).open();
        }
    }

    @EventHandler
    public void onMerchantDamage(EntityDamageEvent event) {
        java.util.Set<String> tags = event.getEntity().getScoreboardTags();
        if (tags.contains(MERCHANT_TAG) || tags.contains(SHOP_TAG) || tags.contains(UPGRADE_TAG)) {
            event.setCancelled(true);
        }
    }

    // ------------------------------------------------------------- pieges / spectateurs

    private void handleTraps(Player player) {
        if (!isPlaying(player)) {
            return;
        }
        BedWarsPlayer bp = players.get(player.getUniqueId());
        if (bp == null || bp.team() == null) {
            return;
        }
        for (TeamColor team : TeamColor.values()) {
            if (team == bp.team()) {
                continue;
            }
            TeamUpgrades state = teamUpgrades.get(team);
            if (state == null || !state.hasTraps()) {
                continue;
            }
            Location base = arena.spawn(team);
            if (base == null || base.getWorld() == null || !base.getWorld().equals(player.getWorld())
                    || player.getLocation().distanceSquared(base) > 144D) {
                continue;
            }
            TrapType trap = state.traps().iterator().next();
            state.removeTrap(trap);
            triggerTrap(player, team, trap);
            return;
        }
    }

    private void triggerTrap(Player player, TeamColor team, TrapType trap) {
        plugin.msg().send(player, "bw.trap-triggered", "trap", trap.label());
        for (BedWarsPlayer member : players.values()) {
            if (member.team() != team) {
                continue;
            }
            Player online = Bukkit.getPlayer(member.uuid());
            if (online == null) {
                continue;
            }
            plugin.msg().send(online, "bw.trap-alert",
                    "trap", trap.label(), "player", player.getName());
            online.playSound(online.getLocation(), Sound.BLOCK_BELL_USE, 0.8F, 1.4F);
        }
        switch (trap) {
            case ALARM -> player.addPotionEffect(
                    new PotionEffect(PotionEffectType.GLOWING, 120, 0, true, false));
            case SLOW -> player.addPotionEffect(
                    new PotionEffect(PotionEffectType.SLOWNESS, 120, 1, true, false));
            case BLIND -> player.addPotionEffect(
                    new PotionEffect(PotionEffectType.BLINDNESS, 100, 0, true, false));
            case COUNTER -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 120, 0, true, false));
                player.damage(3.0D);
            }
        }
    }

    private void giveSpectatorCompass(Player player) {
        player.getInventory().setItem(0, Items.of(Material.COMPASS,
                "&e&lBoussole spectateur",
                List.of("&7Clic droit pour suivre un joueur en vie.",
                        "&7Tu peux aussi utiliser &f/bw spectate <joueur>&7.")));
        player.getInventory().setHeldItemSlot(0);
    }

    public List<Player> alivePlayersList() {
        List<Player> out = new ArrayList<>();
        for (BedWarsPlayer bp : players.values()) {
            if (bp.alive() && !bp.eliminated()) {
                Player player = Bukkit.getPlayer(bp.uuid());
                if (player != null) {
                    out.add(player);
                }
            }
        }
        return out;
    }

    public void spectate(Player spectator, Player target) {
        BedWarsPlayer viewer = players.get(spectator.getUniqueId());
        BedWarsPlayer watched = players.get(target.getUniqueId());
        if (viewer == null || !viewer.eliminated()) {
            plugin.msg().send(spectator, "bw.spectate-only");
            return;
        }
        if (watched == null || !watched.alive() || watched.eliminated()) {
            plugin.msg().send(spectator, "bw.spectate-invalid");
            return;
        }
        spectator.teleport(target.getLocation());
        plugin.msg().send(spectator, "bw.spectate-teleported", "player", target.getName());
    }

    @EventHandler
    public void onCompass(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.COMPASS) {
            return;
        }
        BedWarsPlayer bp = players.get(player.getUniqueId());
        if (bp == null || !bp.eliminated()) {
            return;
        }
        event.setCancelled(true);
        new SpectatorGui(plugin, player, this).open();
    }

    // ------------------------------------------------------------- fin

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPendingInventory(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        BedWarsPlayer bp = players.get(uuid);
        if (bp != null && state == State.RUNNING && offline.containsKey(uuid)) {
            rejoin(player, bp);
        }
    }

    private void recordStats(TeamColor winner) {
        for (BedWarsPlayer bp : players.values()) {
            boolean win = winner != null && bp.team() == winner;
            try {
                statsDao.record(bp.uuid(), bp.name(), win, bp.kills(), bp.deaths(), bp.beds());
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Statistiques BedWars non enregistrees pour "
                        + bp.name() + " : " + e.getMessage());
            }
        }
    }

    private void eliminate(Player player, BedWarsPlayer bp) {
        if (bp.eliminated()) {
            return;
        }
        bp.eliminate();
        respawning.remove(player.getUniqueId());
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setItemInOffHand(null);
        player.setGameMode(GameMode.SPECTATOR);
        if (arena.spectator() != null) {
            player.teleport(arena.spectator());
        }
        giveSpectatorCompass(player);
        plugin.msg().send(player, "bw.eliminated");
        plugin.msg().send(player, "bw.spectator");
        plugin.msg().send(player, "bw.spectator-compass");
        broadcastRaw("&c" + player.getName() + " &7est elimine.");
        checkWin();
    }

    private void checkWin() {
        if (state != State.RUNNING) {
            return;
        }
        List<TeamColor> alive = new ArrayList<>();
        for (TeamColor team : TeamColor.values()) {
            if (!teamPlayers(team).isEmpty()) {
                alive.add(team);
            }
        }
        if (alive.size() <= 1) {
            endGame(alive.isEmpty() ? null : alive.get(0));
        }
    }

    private void endGame(TeamColor winner) {
        if (state == State.ENDING) {
            return;
        }
        boolean countStats = state == State.RUNNING;
        state = State.ENDING;
        cancelCountdown();
        if (generatorTask != null) {
            generatorTask.cancel();
            generatorTask = null;
        }
        if (scoreboardTask != null) {
            scoreboardTask.cancel();
            scoreboardTask = null;
        }
        if (healTask != null) {
            healTask.cancel();
            healTask = null;
        }
        if (winner != null) {
            broadcast("bw.win", "team", winner.display());
            for (BedWarsPlayer bp : players.values()) {
                Player player = Bukkit.getPlayer(bp.uuid());
                if (player != null) {
                    Fx.title(player, "&a&lVICTOIRE", "&7Equipe " + winner.display(), 0, 60, 10);
                    player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1F, 1F);
                }
            }
        } else {
            broadcastRaw("&ePartie terminee : aucune equipe gagnante.");
        }
        if (countStats) {
            recordStats(winner);
        }
        for (BedWarsPlayer bp : new ArrayList<>(players.values())) {
            Player player = Bukkit.getPlayer(bp.uuid());
            if (player != null) {
                restoreOrDefer(player, bp);
            } else {
                offline.remove(bp.uuid());
            }
        }
        players.clear();
        offline.clear();
        offlineSince.clear();
        removeMerchants();
        respawning.clear();
        arenaVotes.clear();
        if (!arenaChoices.isEmpty()) {
            arena = arenaChoices.get(0);
        }
        generators.clear();
        restoreMap();
        bedBlocks.clear();
        for (TeamColor team : TeamColor.values()) {
            bedAlive.put(team, true);
        }
        state = State.WAITING;
        countdown = 0;
    }

    private void restoreMap() {
        for (Map.Entry<Location, BlockData> entry : changedBlocks.entrySet()) {
            Location location = entry.getKey();
            if (location.getWorld() == null) {
                continue;
            }
            location.getWorld().getBlockAt(location).setBlockData(entry.getValue(), false);
        }
        changedBlocks.clear();
    }

    private void record(Block block) {
        if (block == null || block.getWorld() == null) {
            return;
        }
        changedBlocks.putIfAbsent(block.getLocation(), block.getBlockData());
    }

    private void clearInventory(Player player) {
        player.setItemOnCursor(null);
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);
        player.getInventory().setItemInOffHand(null);
    }

    /** Restaure immediatement, ou apres le respawn vanilla si le joueur est mort. */
    private void restoreOrDefer(Player player, BedWarsPlayer bp) {
        if (player.isDead()) {
            pendingRespawnRestore.put(player.getUniqueId(), bp);
            return;
        }
        restore(player, bp);
    }

    /** Sortie de BedWars : inventaire vide, retour a la position et au mode de jeu d'avant. */
    private void restore(Player player, BedWarsPlayer bp) {
        clearInventory(player);
        player.setGameMode(bp.previousGameMode());
        player.setAllowFlight(bp.previousAllowFlight());
        player.setFlying(bp.previousAllowFlight() && bp.previousFlying());
        player.setFireTicks(0);
        player.setFallDistance(0F);
        player.setFoodLevel(20);
        player.setHealth(maxHealth(player));
        BedWarsScoreboard.clear(player, bp.previousScoreboard());
        if (bp.previousLocation() != null && bp.previousLocation().getWorld() != null) {
            player.teleport(bp.previousLocation());
        } else if (arena.lobby() != null) {
            player.teleport(arena.lobby());
        }
    }

    private void tickGame() {
        if (state != State.RUNNING) {
            return;
        }
        updateGameBoards();
        tickOffline();
    }

    /** Elimine les joueurs deconnectes depuis trop longtemps pour debloquer la partie. */
    private void tickOffline() {
        if (offlineSince.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        long grace = Math.max(5, plugin.cfg().get("bedwars").integer("disconnect-grace-seconds", 60)) * 1000L;
        for (Map.Entry<UUID, Long> entry : new ArrayList<>(offlineSince.entrySet())) {
            if (now - entry.getValue() < grace) {
                continue;
            }
            offlineSince.remove(entry.getKey());
            BedWarsPlayer bp = players.get(entry.getKey());
            if (bp == null || bp.eliminated()) {
                continue;
            }
            offline.remove(entry.getKey());
            respawning.remove(entry.getKey());
            bp.eliminate();
            broadcastRaw("&c" + bp.name() + " &7est elimine (deconnexion trop longue).");
            checkWin();
            if (state != State.RUNNING) {
                return;
            }
        }
    }

    private void updateGameBoards() {
        if (state != State.RUNNING) {
            return;
        }
        for (BedWarsPlayer bp : players.values()) {
            Player player = Bukkit.getPlayer(bp.uuid());
            if (player == null) {
                continue;
            }
            BedWarsScoreboard.game(player, bp.team(),
                    bedAlive.getOrDefault(bp.team(), false), bp.kills(),
                    activeTeams(), alivePlayers(), maxTeams());
        }
    }

    private void updateWaitingBoards() {
        for (BedWarsPlayer bp : players.values()) {
            Player player = Bukkit.getPlayer(bp.uuid());
            if (player == null) {
                continue;
            }
            BedWarsScoreboard.waiting(player, players.size(), minPlayers(), countdown);
        }
    }

    private int activeTeams() {
        int count = 0;
        for (TeamColor team : TeamColor.values()) {
            if (!teamPlayers(team).isEmpty()) {
                count++;
            }
        }
        return count;
    }

    private int alivePlayers() {
        int count = 0;
        for (BedWarsPlayer bp : players.values()) {
            if (bp.alive()) {
                count++;
            }
        }
        return count;
    }

    private List<BedWarsPlayer> teamPlayers(TeamColor team) {
        List<BedWarsPlayer> list = new ArrayList<>();
        for (BedWarsPlayer bp : players.values()) {
            if (bp.team() == team && !bp.eliminated()) {
                list.add(bp);
            }
        }
        return list;
    }

    private String teamSummary() {
        StringBuilder sb = new StringBuilder();
        for (TeamColor team : activeTeamColors()) {
            if (!sb.isEmpty()) {
                sb.append("&8, ");
            }
            sb.append(team.colored()).append(" &7").append(teamPlayers(team).size());
        }
        return Text.color(sb.toString());
    }

    private double maxHealth(Player player) {
        var attribute = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        return attribute == null ? 20D : attribute.getValue();
    }

    private static ItemStack copy(ItemStack item) {
        return item == null ? null : item.clone();
    }

    private static ItemStack[] copy(ItemStack[] source) {
        if (source == null) {
            return new ItemStack[0];
        }
        ItemStack[] out = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            out[i] = source[i] == null ? null : source[i].clone();
        }
        return out;
    }

    private void broadcast(String key, Object... placeholders) {
        for (UUID uuid : players.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.msg().send(player, key, placeholders);
            }
        }
    }

    private void broadcastRaw(String message) {
        for (UUID uuid : players.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.msg().sendRaw(player, plugin.msg().prefix() + message);
            }
        }
    }

    public void shutdown() {
        if (state == State.RUNNING || state == State.COUNTDOWN || state == State.WAITING) {
            endGame(null);
        }
    }
}
