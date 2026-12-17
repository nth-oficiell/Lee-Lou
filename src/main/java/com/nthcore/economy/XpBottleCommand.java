package com.nthcore.economy;

import com.nthcore.NTHCore;
import com.nthcore.core.Fx;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Locale;

/** /bouteille-xp [nombre|tout] : stocke ses niveaux dans des bouteilles echangeables. */
public final class XpBottleCommand implements CommandExecutor, TabCompleter, Listener {

    private final NTHCore plugin;
    private final NamespacedKey key;

    public XpBottleCommand(NTHCore plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "xp_bottle_levels");
    }

    private int levelsPerBottle() {
        return Math.max(1, plugin.cfg().economy().integer("xp-bottle.levels", 10));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.msg().send(sender, "general.players-only");
            return true;
        }
        if (!player.hasPermission("nthcore.xpbottle")) {
            plugin.msg().send(player, "general.no-permission");
            return true;
        }
        int perBottle = levelsPerBottle();
        int bottles;
        if (args.length == 0) {
            bottles = 1;
        } else if (args[0].equalsIgnoreCase("tout") || args[0].equalsIgnoreCase("all")) {
            bottles = player.getLevel() / perBottle;
        } else {
            try {
                bottles = Integer.parseInt(args[0].trim());
            } catch (NumberFormatException e) {
                plugin.msg().send(player, "general.usage", "usage", "/bouteille-xp [nombre|tout]");
                return true;
            }
            if (bottles <= 0 || bottles > 1000) {
                plugin.msg().send(player, "general.invalid-number");
                return true;
            }
        }
        long needed = bottles <= 0 ? perBottle : (long) bottles * perBottle;
        if (bottles <= 0 || player.getLevel() < needed) {
            plugin.msg().send(player, "economy.xp-bottle.not-enough",
                    "levels", needed, "have", player.getLevel());
            Fx.error(player);
            return true;
        }
        ItemStack sample = bottle(perBottle);
        if (!Items.hasSpace(player, sample, bottles)) {
            plugin.msg().send(player, "general.no-space");
            Fx.error(player);
            return true;
        }
        player.setLevel((int) Math.max(0L, player.getLevel() - needed));
        for (int i = 0; i < bottles; i++) {
            Items.give(player, bottle(perBottle));
        }
        plugin.msg().send(player, "economy.xp-bottle.stored",
                "count", bottles, "levels", needed);
        Fx.success(player);
        return true;
    }

    private ItemStack bottle(int levels) {
        ItemStack item = new ItemStack(Material.EXPERIENCE_BOTTLE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.color("&a&lBouteille d'XP"));
            meta.setLore(Text.color(List.of(
                    "&7Contient &f" + levels + " niveau" + (levels > 1 ? "x" : "") + " d'experience.",
                    "",
                    "&eClic droit pour boire")));
            meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, levels);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item == null || item.getType() != Material.EXPERIENCE_BOTTLE || !item.hasItemMeta()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        Integer levels = meta.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        if (levels == null || levels <= 0) {
            return;
        }
        event.setCancelled(true);
        if (item.getAmount() <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            item.setAmount(item.getAmount() - 1);
        }
        long newLevels = (long) player.getLevel() + levels;
        player.setLevel((int) Math.min(1_000_000L, newLevels));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8F, 1.2F);
        plugin.msg().send(player, "economy.xp-bottle.drunk", "levels", levels);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            if ("tout".startsWith(prefix)) {
                return List.of("tout");
            }
        }
        return List.of();
    }
}
