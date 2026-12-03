package com.nthcore.quests;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Module;
import com.nthcore.core.Text;
import com.nthcore.gui.Gui;
import com.nthcore.storage.ProgressDao;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Quetes quotidiennes et hebdomadaires.
 *
 * Les periodes ne sont jamais "reinitialisees" en masse : chaque periode
 * possede une cle (date pour DAILY, lundi de la semaine pour WEEKLY). Quand la
 * cle change, les progres enregistres deviennent simplement ceux de la
 * nouvelle periode, sans ecriture lourde sur la base.
 */
public final class QuestsModule implements Module, Listener {

    private final NTHCore plugin;
    private final Map<String, QuestDef> quests = new LinkedHashMap<>();
    private final ProgressDao dao;
    private final Object claimLock = new Object();

    public QuestsModule(NTHCore plugin) {
        this.plugin = plugin;
        this.dao = plugin.progress();
    }

    @Override
    public String id() {
        return "quests";
    }

    @Override
    public void enable() {
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("quests", new QuestsCommand(plugin, this));
    }

    @Override
    public void disable() {
        quests.clear();
    }

    @Override
    public void reload() {
        load();
    }

    @Override
    public String status() {
        return quests.size() + " quetes";
    }

    // --------------------------------------------------------------- chargement

    private void load() {
        quests.clear();
        Set<String> ids = plugin.cfg().quests().keys("quests");
        for (String id : ids) {
            String base = "quests." + id + ".";
            QuestDef.Type type = QuestDef.Type.parse(plugin.cfg().quests().str(base + "type", ""));
            if (type == null) {
                plugin.getLogger().warning("Quete '" + id + "' ignoree : type inconnu.");
                continue;
            }
            QuestDef.Period period = QuestDef.Period.parse(plugin.cfg().quests().str(base + "period", "DAILY"));
            int target = Math.max(1, plugin.cfg().quests().integer(base + "target", 1));

            Set<Material> materials = new HashSet<>();
            for (String raw : plugin.cfg().quests().strings(base + "materials", List.of())) {
                Material material = Material.matchMaterial(raw);
                if (material == null) {
                    plugin.getLogger().warning("Quete '" + id + "' : materiau inconnu '" + raw + "'.");
                } else {
                    materials.add(material);
                }
            }

            Set<EntityType> mobs = new HashSet<>();
            for (String raw : plugin.cfg().quests().strings(base + "mobs", List.of())) {
                try {
                    mobs.add(EntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warning("Quete '" + id + "' : entite inconnue '" + raw + "'.");
                }
            }

            Material icon = Material.matchMaterial(plugin.cfg().quests().str(base + "icon", "PAPER"));
            if (icon == null) {
                icon = Material.PAPER;
            }
            long money = plugin.cfg().quests().money(base + "reward-money", "0");
            long xp = Math.max(0L, plugin.cfg().quests().lng(base + "reward-xp", 0L));
            String name = plugin.cfg().quests().colored(base + "name", "&b&l" + Text.capitalize(id));
            List<String> lore = plugin.cfg().quests().coloredList(base + "lore", List.of());

            quests.put(id, new QuestDef(id, type, period, target, Set.copyOf(materials), Set.copyOf(mobs),
                    money, xp, icon, name, List.copyOf(lore)));
        }
        plugin.getLogger().info("Quetes chargees : " + quests.size() + ".");
    }

    public Collection<QuestDef> quests() {
        return quests.values();
    }

    public QuestDef quest(String id) {
        return quests.get(id);
    }

    public void open(Player player) {
        Gui gui = new QuestsGui(plugin, this, player);
        gui.open();
    }

    // ----------------------------------------------------------------- periodes

    private int resetHour() {
        return Math.max(0, Math.min(23, plugin.cfg().quests().integer("settings.daily-reset-hour", 4)));
    }

    private DayOfWeek weeklyResetDay() {
        try {
            return DayOfWeek.valueOf(plugin.cfg().quests()
                    .str("settings.weekly-reset-day", "MONDAY").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return DayOfWeek.MONDAY;
        }
    }

    /** Cle de periode courante, stable pendant toute la periode. */
    public String periodKey(QuestDef.Period period) {
        LocalDateTime now = LocalDateTime.now();
        if (period == QuestDef.Period.WEEKLY) {
            LocalDate monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(weeklyResetDay()));
            return "W-" + monday;
        }
        LocalDate date = now.toLocalDate();
        if (now.getHour() < resetHour()) {
            date = date.minusDays(1);
        }
        return "D-" + date;
    }

    /** Temps restant avant la prochaine reinitialisation. */
    public long millisUntilReset(QuestDef.Period period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next;
        if (period == QuestDef.Period.WEEKLY) {
            LocalDate nextDay = now.toLocalDate().with(TemporalAdjusters.nextOrSame(weeklyResetDay()));
            next = nextDay.atTime(LocalTime.MIDNIGHT);
            if (!next.isAfter(now)) {
                next = next.plusWeeks(1);
            }
        } else {
            next = now.toLocalDate().atTime(resetHour(), 0);
            if (!next.isAfter(now)) {
                next = next.plusDays(1);
            }
        }
        return Math.max(0L, java.time.Duration.between(now, next).toMillis());
    }

    // ------------------------------------------------------------------ progres

    public int progress(Player player, QuestDef quest) {
        return Math.min(quest.target(), dao.questProgress(player.getUniqueId(), quest.id(),
                periodKey(quest.period())));
    }

    public boolean claimed(Player player, QuestDef quest) {
        return dao.questClaimed(player.getUniqueId(), quest.id(), periodKey(quest.period()));
    }

    public boolean completed(Player player, QuestDef quest) {
        return progress(player, quest) >= quest.target();
    }

    private void increment(Player player, QuestDef.Type type, Material material, EntityType mob) {
        if (player == null || !player.hasPermission("nthcore.quests")) {
            return;
        }
        for (QuestDef def : quests.values()) {
            if (def.type() != type) {
                continue;
            }
            if (material != null && type == QuestDef.Type.MINE_BLOCKS
                    && !def.materials().isEmpty() && !def.materials().contains(material)) {
                continue;
            }
            if (material != null && type == QuestDef.Type.HARVEST && !def.materials().contains(material)) {
                continue;
            }
            if (mob != null && type == QuestDef.Type.KILL_MOBS
                    && !def.mobs().isEmpty() && !def.mobs().contains(mob)) {
                continue;
            }
            String period = periodKey(def.period());
            int before = dao.questProgress(player.getUniqueId(), def.id(), period);
            if (before >= def.target()) {
                continue;
            }
            int after = dao.addQuestProgress(player.getUniqueId(), def.id(), period, 1);
            if (before < def.target() && after >= def.target()) {
                plugin.msg().send(player, "quests.completed", "quest", Text.plain(def.name()),
                        "money", Text.money(def.money()), "xp", def.xp());
                Fx.success(player);
                Fx.title(player, "&a&lQuete terminée", "&f" + Text.plain(def.name()), 10, 40, 10);
                if (plugin.cfg().quests().bool("settings.announce-completion", false)) {
                    plugin.msg().broadcast("quests.completed", "quest", Text.plain(def.name()),
                            "money", Text.money(def.money()), "xp", def.xp());
                }
            }
        }
    }

    // -------------------------------------------------------------------- claim

    public boolean claim(Player player, QuestDef quest) {
        String period = periodKey(quest.period());
        synchronized (claimLock) {
            if (dao.questClaimed(player.getUniqueId(), quest.id(), period)) {
                plugin.msg().send(player, "quests.already");
                Fx.error(player);
                return false;
            }
            if (dao.questProgress(player.getUniqueId(), quest.id(), period) < quest.target()) {
                plugin.msg().send(player, "quests.not-completed");
                Fx.error(player);
                return false;
            }
            dao.claimQuest(player.getUniqueId(), quest.id(), period);
            plugin.economy().deposit(player.getUniqueId(), quest.money());
            if (quest.xp() > 0) {
                plugin.economy().addXp(player.getUniqueId(), quest.xp());
            }
            plugin.msg().send(player, "quests.claimed");
            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&7Récompense : &e"
                    + Text.money(quest.money()) + " &7et &b" + quest.xp() + " XP&7.");
            Fx.success(player);
        }
        return true;
    }

    // ---------------------------------------------------------------- listeners

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Block block = event.getBlock();
        Material material = block.getType();
        increment(player, QuestDef.Type.MINE_BLOCKS, material, null);
        if (block.getBlockData() instanceof Ageable age && age.getAge() >= age.getMaximumAge()) {
            increment(player, QuestDef.Type.HARVEST, material, null);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return;
        }
        Player killer = entity.getKiller();
        if (killer == null) {
            return;
        }
        increment(killer, QuestDef.Type.KILL_MOBS, null, entity.getType());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || killer.getUniqueId().equals(event.getEntity().getUniqueId())) {
            return;
        }
        increment(killer, QuestDef.Type.PVP_KILLS, null, null);
    }

    // --------------------------------------------------------------------- util

    /** Progression de toutes les quetes d'une periode pour un joueur (une seule requete). */
    public Map<String, Integer> progressMap(UUID uuid, QuestDef.Period period) {
        return dao.questProgress(uuid, periodKey(period));
    }

    public Set<String> claimedSet(UUID uuid, QuestDef.Period period) {
        try {
            return dao.claimedQuests(uuid, periodKey(period));
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.FINE, "Lecture des quetes reclamees impossible", e);
            return Set.of();
        }
    }
}
