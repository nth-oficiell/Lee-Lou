package com.nthcore.kits;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/** Chargement, permissions, cooldowns et distribution des kits. */
public final class KitService {

    private final NTHCore plugin;
    private final Map<String, KitDef> kits = new LinkedHashMap<>();

    public KitService(NTHCore plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        migrateConfig();
        kits.clear();
        ConfigurationSection section = plugin.cfg().kits().section("kits");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection kit = section.getConfigurationSection(id);
            if (kit == null) {
                continue;
            }
            Material icon = Material.matchMaterial(kit.getString("icon", "CHEST"));
            if (icon == null) {
                icon = Material.CHEST;
            }
            String permission = kit.getString("permission", "nthcore.kit." + id);
            String role = kit.getString("role", "");
            if (role != null && role.isBlank()) {
                role = null;
            }
            long cooldown;
            try {
                cooldown = Text.parseDuration(kit.getString("cooldown", "24h"));
            } catch (RuntimeException e) {
                cooldown = 86_400_000L;
            }
            List<String> description = new ArrayList<>(kit.getStringList("description"));
            List<ItemStack> items = new ArrayList<>();
            for (Map<?, ?> map : kit.getMapList("items")) {
                Object raw = map.get("material");
                Material material = raw == null ? null : Material.matchMaterial(String.valueOf(raw));
                if (material == null) {
                    continue;
                }
                int amount = map.get("amount") instanceof Number number ? number.intValue() : 1;
                String name = map.get("name") == null ? null : String.valueOf(map.get("name"));
                List<String> lore = new ArrayList<>();
                if (map.get("lore") instanceof List<?> list) {
                    for (Object line : list) {
                        lore.add(String.valueOf(line));
                    }
                }
                ItemStack built = Items.plain(material, name, lore, amount);
                if (map.get("enchantments") instanceof Map<?, ?> enchantments) {
                    ItemMeta meta = built.getItemMeta();
                    if (meta != null) {
                        for (Map.Entry<?, ?> entry : enchantments.entrySet()) {
                            String key = String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT);
                            Enchantment enchantment = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key));
                            if (enchantment == null) {
                                continue;
                            }
                            int level = entry.getValue() instanceof Number number ? number.intValue() : 1;
                            meta.addEnchant(enchantment, Math.max(1, level), true);
                        }
                        built.setItemMeta(meta);
                    }
                }
                items.add(built);
            }
            kits.put(id.toLowerCase(Locale.ROOT), new KitDef(id.toLowerCase(Locale.ROOT),
                    Text.color(kit.getString("name", "&b&l" + id)),
                    icon, kit.getInt("slot", 10), permission, role, cooldown, description, items));
        }
    }

    /** Remplace l'ancien kits.yml (sans "kits-version") par la nouvelle version, avec sauvegarde. */
    private void migrateConfig() {
        Conf conf = plugin.cfg().kits();
        if (conf.integer("kits-version", 0) >= 2 || plugin.getResource("kits.yml") == null) {
            return;
        }
        File file = new File(plugin.getDataFolder(), "kits.yml");
        if (!file.exists()) {
            return;
        }
        File backup = new File(plugin.getDataFolder(), "kits.yml.old");
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            plugin.saveResource("kits.yml", true);
            conf.reload();
            plugin.getLogger().info("kits.yml mis a jour (ancien fichier sauvegarde dans kits.yml.old).");
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Mise a jour de kits.yml impossible", e);
        }
    }

    public KitDef kit(String id) {
        return id == null ? null : kits.get(id.toLowerCase(Locale.ROOT));
    }

    public List<KitDef> all() {
        return new ArrayList<>(kits.values());
    }

    public boolean unlocked(Player player, KitDef kit) {
        if (player.hasPermission("nthcore.kit.admin") || player.hasPermission(kit.permission())) {
            return true;
        }
        if (kit.role() != null) {
            com.nthcore.roles.RolesModule roles = plugin.modules().get("roles", com.nthcore.roles.RolesModule.class);
            if (roles != null && roles.hasRole(player.getUniqueId(), kit.role())) {
                return true;
            }
        }
        return false;
    }

    public long cooldownLeft(Player player, KitDef kit) {
        if (player.hasPermission("nthcore.kit.admin")) {
            return 0L;
        }
        long last;
        try {
            last = Long.parseLong(plugin.prefs().get(player.getUniqueId(), "kit." + kit.id(), "0"));
        } catch (NumberFormatException e) {
            last = 0L;
        }
        long until = last + kit.cooldownMillis();
        return Math.max(0L, until - System.currentTimeMillis());
    }

    /** Vérifie que tous les objets tiennent avant de distribuer quoi que ce soit. */
    public boolean hasRoom(Player player, KitDef kit) {
        for (ItemStack item : kit.items()) {
            if (!Items.hasSpace(player, item, item.getAmount())) {
                return false;
            }
        }
        return true;
    }

    public boolean claim(Player player, KitDef kit) {
        if (!unlocked(player, kit)) {
            plugin.msg().send(player, "kits.locked");
            return false;
        }
        long left = cooldownLeft(player, kit);
        if (left > 0) {
            plugin.msg().send(player, "kits.cooldown", "time", Text.duration(left));
            return false;
        }
        if (!hasRoom(player, kit)) {
            plugin.msg().send(player, "kits.no-space");
            return false;
        }
        for (ItemStack item : kit.items()) {
            Items.give(player, item.clone());
        }
        plugin.prefs().set(player.getUniqueId(), "kit." + kit.id(), String.valueOf(System.currentTimeMillis()));
        plugin.msg().send(player, "kits.received", "kit", Text.plain(kit.name()));
        com.nthcore.core.Fx.success(player);
        return true;
    }
}
