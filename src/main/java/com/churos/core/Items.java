package com.churos.core;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Construction d'items et utilitaires d'inventaire. */
public final class Items {

    private static NamespacedKey menuKey;

    private Items() {
    }

    public static NamespacedKey menuKey() {
        if (menuKey == null) {
            menuKey = new NamespacedKey(ChurosSMP.get(), "menu_item");
        }
        return menuKey;
    }

    public static ItemStack of(Material material, String name, List<String> lore, int amount, boolean glow) {
        ItemStack item = new ItemStack(material, Math.max(1, Math.min(material.getMaxStackSize(), amount)));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (name != null && !name.isEmpty()) {
                meta.setDisplayName(Text.color(name));
            }
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(Text.color(lore));
            }
            if (glow) {
                meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            }
            meta.getPersistentDataContainer().set(menuKey(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Item normal (non marque comme item de menu), pour les kits et recompenses. */
    public static ItemStack plain(Material material, String name, List<String> lore, int amount) {
        ItemStack item = new ItemStack(material, Math.max(1, Math.min(material.getMaxStackSize(), amount)));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (name != null && !name.isEmpty()) {
                meta.setDisplayName(Text.color(name));
            }
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(Text.color(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    public static ItemStack of(Material material, String name, List<String> lore) {
        return of(material, name, lore, 1, false);
    }

    public static ItemStack of(Material material, String name, String... lore) {
        return of(material, name, Arrays.asList(lore), 1, false);
    }

    public static ItemStack button(Material material, String name, List<String> lore) {
        return of(material, name, lore, 1, false);
    }

    public static ItemStack glowButton(Material material, String name, List<String> lore) {
        return of(material, name, lore, 1, true);
    }

    public static ItemStack filler(Material material) {
        return of(material, " ", List.of(), 1, false);
    }

    public static ItemStack frame() {
        return filler(Material.GRAY_STAINED_GLASS_PANE);
    }

    public static ItemStack head(UUID owner, String name, List<String> lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof SkullMeta skull) {
            try {
                skull.setOwningPlayer(Bukkit.getOfflinePlayer(owner));
            } catch (Exception ignored) {
                // Profil indisponible : tete par defaut.
            }
            if (name != null) {
                skull.setDisplayName(Text.color(name));
            }
            if (lore != null && !lore.isEmpty()) {
                skull.setLore(Text.color(lore));
            }
            skull.getPersistentDataContainer().set(menuKey(), PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(skull);
        }
        return item;
    }

    public static boolean isMenuItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(menuKey(), PersistentDataType.BYTE);
    }

    public static String displayName(ItemStack item) {
        if (item == null) {
            return "";
        }
        if (item.hasItemMeta() && item.getItemMeta() != null && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().getDisplayName();
        }
        return Text.niceMaterial(item.getType().name());
    }

    /** Donne les items au joueur, et jette au sol tout ce qui ne rentre pas. */
    public static void give(Player player, Collection<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            give(player, stack);
        }
    }

    public static void give(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.getType().isAir()) {
            return;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(stack.clone());
        for (ItemStack rest : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), rest);
        }
    }

    public static boolean hasSpace(Player player, ItemStack stack, int amount) {
        int maxStack = Math.max(1, stack.getType().getMaxStackSize());
        int needed = amount;
        Inventory inv = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack current = inv.getItem(slot);
            if (current == null || current.getType().isAir()) {
                needed -= maxStack;
            } else if (current.isSimilar(stack)) {
                needed -= Math.max(0, maxStack - current.getAmount());
            }
            if (needed <= 0) {
                return true;
            }
        }
        return needed <= 0;
    }

    public static int count(Player player, Material material) {
        int total = 0;
        Inventory inv = player.getInventory();
        int limit = Math.min(36, inv.getSize());
        for (int slot = 0; slot < limit; slot++) {
            ItemStack item = inv.getItem(slot);
            if (item != null && item.getType() == material) {
                total += item.getAmount();
            }
        }
        return total;
    }

    /** Retire une quantite precise d'un materiau, retourne false si insuffisant. */
    public static boolean remove(Player player, Material material, int amount) {
        if (count(player, material) < amount) {
            return false;
        }
        int left = amount;
        Inventory inv = player.getInventory();
        int limit = Math.min(36, inv.getSize());
        for (int slot = 0; slot < limit && left > 0; slot++) {
            ItemStack item = inv.getItem(slot);
            if (item == null || item.getType() != material) {
                continue;
            }
            int take = Math.min(left, item.getAmount());
            left -= take;
            if (item.getAmount() == take) {
                inv.setItem(slot, null);
            } else {
                item.setAmount(item.getAmount() - take);
                inv.setItem(slot, item);
            }
        }
        return left == 0;
    }

    public static List<String> lore(String... lines) {
        List<String> list = new ArrayList<>();
        for (String line : lines) {
            list.add(line);
        }
        return list;
    }

    public static List<String> withFooter(List<String> base, String... footer) {
        List<String> out = new ArrayList<>(base);
        out.addAll(Arrays.asList(footer));
        return out;
    }
}
