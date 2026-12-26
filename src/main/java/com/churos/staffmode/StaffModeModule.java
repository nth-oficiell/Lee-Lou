package com.churos.staffmode;

import com.churos.ChurosSMP;
import com.churos.core.Module;
import com.churos.staff.StaffModule;
import com.churos.staff.VanishService;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mode staff : vol, vision nocturne et vanish automatique, avec interdiction
 * de se donner des objets ou de modifier l'inventaire d'un joueur. Aucun
 * inventaire n'est copie : le mode ne fait que changer l'etat du joueur.
 */
public final class StaffModeModule implements Module, Listener {

    private static final Set<String> BLOCKED_COMMANDS = Set.of(
            "give", "item", "i", "exp", "xp", "enchant", "enchanting");

    private final ChurosSMP plugin;
    private final Map<UUID, Previous> states = new HashMap<>();

    public StaffModeModule(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public String id() {
        return "staffmode";
    }

    @Override
    public void enable() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.command("staffmode", new StaffModeCommand(plugin, this));
    }

    @Override
    public void disable() {
        for (UUID uuid : Set.copyOf(states.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                exit(player, false);
            } else {
                states.remove(uuid);
            }
        }
    }

    @Override
    public String status() {
        return states.size() + " membre(s) du staff en mode staff";
    }

    public boolean isInStaffMode(Player player) {
        return player != null && states.containsKey(player.getUniqueId());
    }

    public boolean isInStaffMode(UUID uuid) {
        return uuid != null && states.containsKey(uuid);
    }

    /** Active ou desactive le mode staff, retourne le nouvel etat. */
    public boolean toggle(Player player) {
        if (states.containsKey(player.getUniqueId())) {
            exit(player, true);
            return false;
        }
        enter(player);
        return true;
    }

    private void enter(Player player) {
        Previous previous = new Previous(
                player.getGameMode(),
                player.getAllowFlight(),
                player.isFlying(),
                player.getPotionEffect(PotionEffectType.NIGHT_VISION));
        states.put(player.getUniqueId(), previous);

        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(true);
        player.setFlying(true);
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION,
                Integer.MAX_VALUE, 0, false, false, false));

        boolean vanished = false;
        StaffModule staff = plugin.modules().get("staff", StaffModule.class);
        VanishService vanish = staff == null ? null : staff.vanish();
        if (vanish != null && !vanish.isVanished(player.getUniqueId())) {
            vanish.toggle(player);
            vanished = true;
        }
        states.put(player.getUniqueId(), previous.withVanished(vanished));

        plugin.msg().send(player, "staffmode.enabled");
    }

    private void exit(Player player, boolean notify) {
        Previous previous = states.remove(player.getUniqueId());
        if (previous == null) {
            return;
        }
        player.setAllowFlight(previous.allowFlight());
        player.setFlying(previous.allowFlight() && previous.flying());
        player.setGameMode(previous.gameMode());

        player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        if (previous.nightVision() != null) {
            player.addPotionEffect(previous.nightVision());
        }

        if (previous.vanishedByMode()) {
            StaffModule staff = plugin.modules().get("staff", StaffModule.class);
            VanishService vanish = staff == null ? null : staff.vanish();
            if (vanish != null && vanish.isVanished(player.getUniqueId())) {
                vanish.toggle(player);
            }
        }
        if (notify) {
            plugin.msg().send(player, "staffmode.disabled");
        }
    }

    // ------------------------------------------------------------- restrictions

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!isInStaffMode(player)) {
            return;
        }
        String message = event.getMessage().trim();
        if (!message.startsWith("/")) {
            return;
        }
        String[] parts = message.substring(1).split("\\s+");
        if (parts.length == 0) {
            return;
        }
        String label = parts[0].toLowerCase(Locale.ROOT);
        int namespace = label.indexOf(':');
        if (namespace >= 0) {
            label = label.substring(namespace + 1);
        }
        if (BLOCKED_COMMANDS.contains(label)) {
            event.setCancelled(true);
            plugin.msg().send(player, "staffmode.no-give");
            return;
        }
        if ((label.equals("gamemode") || label.equals("gm")) && parts.length >= 2) {
            String mode = parts[1].toLowerCase(Locale.ROOT);
            boolean creative = mode.equals("creative") || mode.equals("1") || mode.equals("c");
            boolean self = parts.length < 3 || parts[2].equalsIgnoreCase(player.getName());
            if (creative && self) {
                event.setCancelled(true);
                plugin.msg().send(player, "staffmode.no-give");
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // Restaure le mode de jeu et le vol avant que le joueur ne quitte.
        if (isInStaffMode(event.getPlayer())) {
            exit(event.getPlayer(), false);
        } else {
            states.remove(event.getPlayer().getUniqueId());
        }
    }

    private record Previous(GameMode gameMode, boolean allowFlight, boolean flying,
                            PotionEffect nightVision, boolean vanishedByMode) {

        Previous(GameMode gameMode, boolean allowFlight, boolean flying, PotionEffect nightVision) {
            this(gameMode, allowFlight, flying, nightVision, false);
        }

        Previous withVanished(boolean vanished) {
            return new Previous(gameMode, allowFlight, flying, nightVision, vanished);
        }
    }
}
