package com.churos.moderation;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** /pop : consomme le totem d'un joueur et chronometre le temps pour le remettre en main. */
public final class PopCheck implements Listener {

    private final ChurosSMP plugin;
    private final Map<UUID, Check> checks = new HashMap<>();
    private BukkitTask task;

    public PopCheck(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    private static final class Check {
        private final CommandSender staff;
        private final String targetName;
        private final long startedAt = System.nanoTime();
        private long poppedAt;
        private boolean popped;

        private Check(CommandSender staff, String targetName) {
            this.staff = staff;
            this.targetName = targetName;
        }
    }

    /** Teste le totem du joueur et lance la mesure. */
    public boolean run(CommandSender sender, Player target) {
        if (!hasTotem(target)) {
            plugin.msg().send(sender, "moderation.pop.no-totem", "player", target.getName());
            return false;
        }
        if (checks.containsKey(target.getUniqueId())) {
            plugin.msg().send(sender, "moderation.pop.busy", "player", target.getName());
            return false;
        }
        Check check = new Check(sender, target.getName());
        checks.put(target.getUniqueId(), check);
        plugin.msg().send(target, "moderation.pop.target");
        plugin.msg().send(sender, "moderation.pop.start", "player", target.getName());
        double lethal = target.getHealth() + target.getAbsorptionAmount() + 20.0D;
        target.damage(lethal);
        if (checks.get(target.getUniqueId()) != check) {
            return false;
        }
        if (!check.popped) {
            checks.remove(target.getUniqueId());
            plugin.msg().send(sender, "moderation.pop.failed", "player", target.getName());
            return false;
        }
        ensureTask();
        return true;
    }

    public void clear() {
        checks.clear();
        stopTask();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Check check = checks.get(player.getUniqueId());
        if (check == null || check.popped) {
            return;
        }
        if (event.isCancelled()) {
            checks.remove(player.getUniqueId());
            plugin.msg().send(check.staff, "moderation.pop.failed", "player", check.targetName);
            return;
        }
        check.popped = true;
        check.poppedAt = System.nanoTime();
    }

    private void ensureTask() {
        if (task == null) {
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        }
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        if (checks.isEmpty()) {
            stopTask();
            return;
        }
        long now = System.nanoTime();
        long timeoutNanos = Math.max(1, plugin.cfg().main().integer("moderation.pop-timeout-seconds", 10))
                * 1_000_000_000L;
        long suspectMs = Math.max(1, plugin.cfg().main().integer("moderation.pop-suspect-ms", 150));
        Iterator<Map.Entry<UUID, Check>> iterator = checks.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Check> entry = iterator.next();
            Check check = entry.getValue();
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                iterator.remove();
                plugin.msg().send(check.staff, "moderation.pop.offline", "player", check.targetName);
                continue;
            }
            if (!check.popped) {
                if (now - check.startedAt > timeoutNanos) {
                    iterator.remove();
                    plugin.msg().send(check.staff, "moderation.pop.failed", "player", check.targetName);
                }
                continue;
            }
            if (!hasTotem(player)) {
                if (now - check.poppedAt > timeoutNanos) {
                    iterator.remove();
                    plugin.msg().send(check.staff, "moderation.pop.timeout", "player", check.targetName,
                            "seconds", timeoutNanos / 1_000_000_000L);
                }
                continue;
            }
            long ms = Math.max(0L, (now - check.poppedAt) / 1_000_000L);
            iterator.remove();
            if (ms <= suspectMs) {
                plugin.msg().send(check.staff, "moderation.pop.suspect", "player", check.targetName, "ms", ms);
            } else {
                plugin.msg().send(check.staff, "moderation.pop.result", "player", check.targetName, "ms", ms);
            }
        }
        if (checks.isEmpty()) {
            stopTask();
        }
    }

    private static boolean hasTotem(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack main = inventory.getItemInMainHand();
        ItemStack off = inventory.getItemInOffHand();
        return (main != null && main.getType() == Material.TOTEM_OF_UNDYING)
                || (off != null && off.getType() == Material.TOTEM_OF_UNDYING);
    }
}
