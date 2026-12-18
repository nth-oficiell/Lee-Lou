package com.nthcore.profile;

import com.nthcore.NTHCore;
import com.nthcore.core.Module;
import com.nthcore.core.Players;
import com.nthcore.core.Text;
import com.nthcore.model.Account;
import com.nthcore.profile.command.LeaderboardCommand;
import com.nthcore.ranks.RanksModule;
import com.nthcore.profile.command.NickCommand;
import com.nthcore.profile.command.ProfileCommand;
import com.nthcore.profile.command.SettingsCommand;
import com.nthcore.profile.command.TagsCommand;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module profil : temps de jeu, statistiques, classements, parametres,
 * titres et pseudos visuels.
 */
public final class ProfileModule implements Module, Listener {

    public record Tag(String id, String display, String permission) {
    }

    private final NTHCore plugin;
    private final Map<UUID, Long> sessions = new ConcurrentHashMap<>();
    private BukkitTask ticker;

    public ProfileModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "profile";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("profile", new ProfileCommand(plugin, this));
        plugin.command("stats", new ProfileCommand(plugin, this));
        plugin.command("playtime", new ProfileCommand(plugin, this));
        plugin.command("level", new ProfileCommand(plugin, this));
        plugin.command("leaderboard", new LeaderboardCommand(plugin, this));
        plugin.command("settings", new SettingsCommand(plugin, this));
        plugin.command("sons-gui", new com.nthcore.profile.command.SoundSettingsCommand(plugin));
        plugin.command("theme", new com.nthcore.profile.command.ThemeCommand(plugin));
        plugin.command("tags", new TagsCommand(plugin, this));
        plugin.command("nick", new NickCommand(plugin, this));
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::flushPlaytime, 1200L, 1200L);
    }

    @Override
    public void disable() {
        if (ticker != null) {
            ticker.cancel();
        }
        flushPlaytime();
        sessions.clear();
    }

    @Override
    public void reload() {
        for (Player online : Bukkit.getOnlinePlayers()) {
            applyDisplay(online);
        }
    }

    // ------------------------------------------------------------- playtime

    private void flushPlaytime() {
        long now = System.currentTimeMillis();
        for (Player online : Bukkit.getOnlinePlayers()) {
            UUID uuid = online.getUniqueId();
            Long start = sessions.put(uuid, now);
            if (start == null) {
                continue;
            }
            long seconds = Math.max(0L, (now - start) / 1000L);
            if (seconds <= 0) {
                continue;
            }
            Account account = plugin.accounts().getOrCreate(uuid, online.getName());
            account.playtime += seconds;
            plugin.accounts().markDirty(account);
        }
    }

    public long playtime(UUID uuid) {
        Long start = sessions.get(uuid);
        long stored = plugin.accounts().get(uuid).playtime;
        if (start == null) {
            return stored;
        }
        return stored + Math.max(0L, (System.currentTimeMillis() - start) / 1000L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.accounts().getOrCreate(player.getUniqueId(), player.getName());
        sessions.put(player.getUniqueId(), System.currentTimeMillis());
        applyDisplay(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Long start = sessions.remove(player.getUniqueId());
        if (start != null) {
            long seconds = Math.max(0L, (System.currentTimeMillis() - start) / 1000L);
            Account account = plugin.accounts().get(player.getUniqueId());
            account.playtime += seconds;
            plugin.accounts().markDirty(account);
        }
        plugin.prefs().unload(player.getUniqueId());
    }

    // ------------------------------------------------------------ statistics

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE) {
            return;
        }
        Account account = plugin.accounts().get(event.getPlayer().getUniqueId());
        account.blocks++;
        plugin.accounts().markDirty(account);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Account victim = plugin.accounts().get(event.getEntity().getUniqueId());
        victim.deaths++;
        plugin.accounts().markDirty(victim);
        Player killer = event.getEntity().getKiller();
        if (killer != null && !killer.getUniqueId().equals(victim.uuid)) {
            Account account = plugin.accounts().get(killer.getUniqueId());
            account.kills++;
            plugin.accounts().markDirty(account);
        }
    }

    // -------------------------------------------------------------- display

    public List<Tag> tags() {
        List<Tag> tags = new ArrayList<>();
        var section = plugin.cfg().main().section("profile.tags");
        if (section == null) {
            return tags;
        }
        for (String key : section.getKeys(false)) {
            tags.add(new Tag(key,
                    section.getString(key + ".display", "&7" + Text.capitalize(key)),
                    section.getString(key + ".permission", "nthcore.tag." + key)));
        }
        return tags;
    }

    public Tag tag(String id) {
        if (id == null) {
            return null;
        }
        for (Tag tag : tags()) {
            if (tag.id().equalsIgnoreCase(id)) {
                return tag;
            }
        }
        return null;
    }

    /** Titre brut (codes couleur & compris), ou chaine vide. */
    private String rawTag(Account account) {
        Tag tag = account == null ? null : tag(account.tag);
        return tag == null ? "" : tag.display();
    }

    /** Titre + pseudo/nick en brut (codes couleur & compris), sans prefixe de role. */
    public String rawDisplayName(Player player) {
        Account account = plugin.accounts().get(player.getUniqueId(), player.getName());
        String nick = account.nick == null || account.nick.isBlank() ? player.getName() : account.nick;
        String tagDisplay = rawTag(account);
        String tagFormat = plugin.cfg().main().str("profile.tag-format", "&8[{tag}&8] &f");
        String nickFormat = plugin.cfg().main().str("profile.nick-format", "&b{nick}");
        String prefix = tagDisplay.isEmpty() ? "" : tagFormat.replace("{tag}", tagDisplay);
        return prefix + nickFormat.replace("{nick}", nick);
    }

    /** Applique le nom au-dessus de la tete et met a jour la tab list. */
    public void applyDisplay(Player player) {
        if (player == null) {
            return;
        }
        player.setDisplayName(Text.color(rawDisplayName(player)));
        RanksModule ranks = plugin.modules() == null ? null
                : plugin.modules().get("ranks", RanksModule.class);
        if (ranks != null) {
            ranks.refreshTab(player);
        }
    }

    // ------------------------------------------------------------------ guis

    public void openProfile(Player viewer, UUID target) {
        new ProfileGui(plugin, viewer, target).open();
    }

    public void openStats(Player viewer, UUID target) {
        new StatsGui(plugin, viewer, target).open();
    }

    public void openSettings(Player player) {
        new SettingsGui(plugin, player).open();
    }

    public void openTags(Player player) {
        new TagsGui(plugin, player).open();
    }

    public void openLeaderboard(Player player, String type) {
        new LeaderboardGui(plugin, player, type).open();
    }

    // ---------------------------------------------------------------- helpers

    public String resolvedName(UUID uuid) {
        return Players.name(plugin, uuid);
    }

}
