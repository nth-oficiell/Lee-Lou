package com.nthcore.homes;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Module;
import com.nthcore.homes.command.EndCommand;
import com.nthcore.homes.command.HomesCommands;
import com.nthcore.homes.command.RtpQueueCommand;
import com.nthcore.homes.gui.HomesGui;
import com.nthcore.model.Home;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;

/** Module homes : homes, spawn, tpa et teleportation aleatoire. */
public final class HomesModule implements Module {

    private static final List<String> COMMANDS = List.of(
            "home", "sethome", "delhome", "homes", "spawn", "setspawn",
            "tpa", "tpahere", "tpaccept", "tpdeny", "tpauto", "rtp");

    private final NTHCore plugin;
    private HomesService homes;
    private Teleports teleports;
    private TpaService tpa;
    private RtpQueueService rtpQueue;

    public HomesModule(NTHCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "homes";
    }

    @Override
    public void enable() {
        this.homes = new HomesService(plugin);
        this.teleports = new Teleports(plugin, homes);
        this.tpa = new TpaService(plugin, teleports);
        Bukkit.getPluginManager().registerEvents(teleports, plugin);
        HomesCommands commands = new HomesCommands(plugin, this);
        for (String name : COMMANDS) {
            plugin.command(name, commands);
        }

        this.rtpQueue = new RtpQueueService(plugin, this);
        Bukkit.getPluginManager().registerEvents(rtpQueue, plugin);
        rtpQueue.start();
        plugin.command("rtpqueue", new RtpQueueCommand(plugin, this));
        plugin.command("end", new EndCommand(plugin, teleports));

        plugin.timer(tpa::expire, 600L, 600L);
    }

    @Override
    public void disable() {
        if (rtpQueue != null) {
            rtpQueue.shutdown();
        }
        if (teleports != null) {
            teleports.shutdown();
        }
        if (tpa != null) {
            tpa.shutdown();
        }
    }

    @Override
    public void reload() {
        // Les valeurs sont relues depuis homes.yml a chaque appel.
    }

    public HomesService homes() {
        return homes;
    }

    public Teleports teleports() {
        return teleports;
    }

    public TpaService tpa() {
        return tpa;
    }

    public RtpQueueService rtpQueue() {
        return rtpQueue;
    }

    public void openHomes(Player player) {
        new HomesGui(plugin, player, this).open();
    }

    public void teleportHome(Player player, Home home) {
        if (home == null) {
            return;
        }
        if (home.toLocation() == null) {
            plugin.msg().send(player, "homes.world-not-found");
            Fx.error(player);
            return;
        }
        com.nthcore.combat.CombatModule combat = plugin.modules() == null ? null
                : plugin.modules().get("combat", com.nthcore.combat.CombatModule.class);
        if (combat != null && combat.inCombat(player.getUniqueId())) {
            plugin.input().ask(player,
                    "&cTu es en combat ! Tape &fconfirmer &cpour te teleporter quand meme.",
                    input -> {
                        if (!player.isOnline()) {
                            return;
                        }
                        if (!input.trim().equalsIgnoreCase("confirmer")) {
                            plugin.msg().sendRaw(player, plugin.msg().prefix() + "&cTeleportation annulee.");
                            Fx.error(player);
                            return;
                        }
                        teleports.teleport(player, home.toLocation(), "homes.teleported", "name", home.name());
                    });
            return;
        }
        teleports.teleport(player, home.toLocation(), "homes.teleported", "name", home.name());
    }

    public void deleteHome(Player player, Home home) {
        if (home == null) {
            return;
        }
        if (homes.delete(player.getUniqueId(), home.name())) {
            plugin.msg().send(player, "homes.deleted", "name", home.name());
            Fx.success(player);
        } else {
            plugin.msg().send(player, "homes.not-found", "name", home.name());
            Fx.error(player);
        }
        openHomes(player);
    }
}
