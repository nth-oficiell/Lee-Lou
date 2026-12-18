package com.nthcore.kits;

import com.nthcore.NTHCore;
import com.nthcore.core.Conf;
import com.nthcore.core.Items;
import com.nthcore.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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

    /** Nombre maximum d'objets affiches et modifiables dans l'editeur. */
    public static final int MAX_ITEMS = 21;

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
                ItemStack decoded = decodeItem(map.get("data"));
                if (decoded != null) {
                    items.add(decoded);
                    continue;
                }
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

    /**
     * Sauvegarde puis met a jour kits.yml : remplacement complet des versions
     * sans "kits-version", retrait des kits de base archer et cuisinier (v3)
     * et ajout du kit crystal (v4) ; les autres kits et leurs personnalisations
     * sont conserves.
     */
    private void migrateConfig() {
        Conf conf = plugin.cfg().kits();
        int version = conf.integer("kits-version", 0);
        if (version >= 4 || plugin.getResource("kits.yml") == null) {
            return;
        }
        File file = new File(plugin.getDataFolder(), "kits.yml");
        if (!file.exists()) {
            return;
        }
        File backup = new File(plugin.getDataFolder(), "kits.yml.old");
        try {
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (version < 2) {
                plugin.saveResource("kits.yml", true);
                conf.reload();
                plugin.getLogger().info("kits.yml mis a jour (ancien fichier sauvegarde dans kits.yml.old).");
                return;
            }
            boolean removed = false;
            if (version < 3) {
                for (String id : new String[]{"archer", "cuisinier"}) {
                    if (conf.raw().contains("kits." + id)) {
                        conf.raw().set("kits." + id, null);
                        removed = true;
                    }
                }
            }
            boolean added = false;
            if (version < 4 && !conf.raw().contains("kits.crystal")) {
                added = copyBundledCrystal(conf);
            }
            conf.raw().set("kits-version", 4);
            conf.save();
            List<String> changes = new ArrayList<>();
            if (removed) {
                changes.add("archer et cuisinier retires");
            }
            if (added) {
                changes.add("kit crystal ajoute");
            }
            changes.add("ancien fichier sauvegarde dans kits.yml.old");
            plugin.getLogger().info("kits.yml mis a jour : " + String.join(", ", changes) + ".");
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Mise a jour de kits.yml impossible", e);
        }
    }

    /** Copie le kit crystal du kits.yml fourni avec le plugin dans la configuration du serveur. */
    private boolean copyBundledCrystal(Conf conf) {
        try (InputStream stream = plugin.getResource("kits.yml")) {
            if (stream == null) {
                return false;
            }
            YamlConfiguration bundled = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            ConfigurationSection source = bundled.getConfigurationSection("kits.crystal");
            if (source == null) {
                return false;
            }
            for (String key : source.getKeys(false)) {
                conf.raw().set("kits.crystal." + key, source.get(key));
            }
            return true;
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING, "Copie du kit crystal impossible", e);
            return false;
        }
    }

    public KitDef kit(String id) {
        return id == null ? null : kits.get(id.toLowerCase(Locale.ROOT));
    }

    /** Remplace un kit en memoire et l'ecrit dans kits.yml. */
    public boolean update(KitDef updated) {
        if (updated == null || !kits.containsKey(updated.id())) {
            return false;
        }
        kits.put(updated.id(), updated);
        writeKit(updated);
        return true;
    }

    public KitDef withItems(KitDef kit, List<ItemStack> items) {
        return new KitDef(kit.id(), kit.name(), kit.icon(), kit.slot(), kit.permission(), kit.role(),
                kit.cooldownMillis(), kit.description(), List.copyOf(items));
    }

    public KitDef withCooldown(KitDef kit, long cooldownMillis) {
        return new KitDef(kit.id(), kit.name(), kit.icon(), kit.slot(), kit.permission(), kit.role(),
                Math.max(1000L, cooldownMillis), kit.description(), kit.items());
    }

    public KitDef withRole(KitDef kit, String role) {
        return new KitDef(kit.id(), kit.name(), kit.icon(), kit.slot(), kit.permission(), role,
                kit.cooldownMillis(), kit.description(), kit.items());
    }

    public KitDef withPermission(KitDef kit, String permission) {
        return new KitDef(kit.id(), kit.name(), kit.icon(), kit.slot(), permission, kit.role(),
                kit.cooldownMillis(), kit.description(), kit.items());
    }

    public KitDef withName(KitDef kit, String name) {
        return new KitDef(kit.id(), name, kit.icon(), kit.slot(), kit.permission(), kit.role(),
                kit.cooldownMillis(), kit.description(), kit.items());
    }

    public KitDef withIcon(KitDef kit, Material icon) {
        return new KitDef(kit.id(), kit.name(), icon == null || icon.isAir() ? kit.icon() : icon, kit.slot(),
                kit.permission(), kit.role(), kit.cooldownMillis(), kit.description(), kit.items());
    }

    public KitDef withDescription(KitDef kit, List<String> description) {
        return new KitDef(kit.id(), kit.name(), kit.icon(), kit.slot(), kit.permission(), kit.role(),
                kit.cooldownMillis(), List.copyOf(description), kit.items());
    }

    public KitDef withSlot(KitDef kit, int slot) {
        return new KitDef(kit.id(), kit.name(), kit.icon(), Math.max(0, Math.min(44, slot)), kit.permission(),
                kit.role(), kit.cooldownMillis(), kit.description(), kit.items());
    }

    /** Vrai si le role existe dans roles.yml (ou si le module roles n'est pas charge). */
    public boolean roleExists(String role) {
        if (role == null || role.isBlank()) {
            return false;
        }
        com.nthcore.roles.RolesModule roles = plugin.modules() == null ? null
                : plugin.modules().get("roles", com.nthcore.roles.RolesModule.class);
        return roles == null || roles.definition(role) != null;
    }

    private void writeKit(KitDef kit) {
        Conf conf = plugin.cfg().kits();
        String base = "kits." + kit.id();
        conf.raw().set(base + ".name", kit.name());
        conf.raw().set(base + ".icon", kit.icon().name());
        conf.raw().set(base + ".slot", kit.slot());
        conf.raw().set(base + ".permission", kit.permission());
        conf.raw().set(base + ".role", kit.role() == null ? "" : kit.role());
        conf.raw().set(base + ".cooldown", durationString(kit.cooldownMillis()));
        conf.raw().set(base + ".description", kit.description());
        List<Map<String, Object>> items = new ArrayList<>();
        for (ItemStack item : kit.items()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("material", item.getType().name());
            map.put("amount", item.getAmount());
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                if (meta.hasDisplayName()) {
                    map.put("name", meta.getDisplayName());
                }
                if (meta.hasLore() && meta.getLore() != null && !meta.getLore().isEmpty()) {
                    map.put("lore", meta.getLore());
                }
                if (!meta.getEnchants().isEmpty()) {
                    Map<String, Integer> enchants = new LinkedHashMap<>();
                    for (Map.Entry<Enchantment, Integer> entry : meta.getEnchants().entrySet()) {
                        enchants.put(entry.getKey().getKey().getKey(), entry.getValue());
                    }
                    map.put("enchantments", enchants);
                }
            }
            try {
                // Conserve l'objet complet (durabilite, potions, composants...).
                map.put("data", java.util.Base64.getEncoder().encodeToString(item.serializeAsBytes()));
            } catch (RuntimeException ignored) {
                // Champs classiques seulement.
            }
            items.add(map);
        }
        conf.raw().set(base + ".items", items);
        conf.save();
    }

    /** Relit un objet serialise en Base64 (kits recents), sinon null. */
    private static ItemStack decodeItem(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            byte[] bytes = java.util.Base64.getDecoder().decode(String.valueOf(raw));
            if (bytes.length == 0) {
                return null;
            }
            ItemStack item = ItemStack.deserializeBytes(bytes);
            return item == null || item.getType().isAir() ? null : item;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String durationString(long millis) {
        long seconds = Math.max(1L, millis / 1000L);
        if (seconds % 86400L == 0) {
            return (seconds / 86400L) + "j";
        }
        if (seconds % 3600L == 0) {
            return (seconds / 3600L) + "h";
        }
        if (seconds % 60L == 0) {
            return (seconds / 60L) + "m";
        }
        return seconds + "s";
    }

    public List<KitDef> all() {
        return new ArrayList<>(kits.values());
    }

    public boolean unlocked(Player player, KitDef kit) {
        if (player.hasPermission("nthcore.kit.admin")) {
            return true;
        }
        if (kit.permission() != null && !kit.permission().isBlank() && player.hasPermission(kit.permission())) {
            return true;
        }
        if (kit.role() != null && !kit.role().isBlank()) {
            com.nthcore.roles.RolesModule roles = plugin.modules() == null ? null
                    : plugin.modules().get("roles", com.nthcore.roles.RolesModule.class);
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

    /**
     * Copie les objets que le joueur a sur lui : inventaire, armure et main
     * secondaire (les objets de menu sont ignores).
     */
    public List<ItemStack> snapshot(Player player) {
        List<ItemStack> items = new ArrayList<>();
        if (player == null) {
            return items;
        }
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType().isAir() || Items.isMenuItem(item)) {
                continue;
            }
            items.add(item.clone());
        }
        return items;
    }

    /** Vérifie que tous les objets tiennent avant de distribuer quoi que ce soit. */
    public boolean hasRoom(Player player, KitDef kit) {
        org.bukkit.inventory.Inventory copy = Bukkit.createInventory(null, 36);
        for (int slot = 0; slot < 36; slot++) {
            ItemStack current = player.getInventory().getItem(slot);
            if (current != null) {
                copy.setItem(slot, current.clone());
            }
        }
        for (ItemStack item : kit.items()) {
            if (!copy.addItem(item.clone()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Limite quotidienne de kits selon les roles (-1 = illimite). */
    public int dailyLimit(Player player) {
        if (player.hasPermission("nthcore.kit.admin")) {
            return -1;
        }
        com.nthcore.roles.RolesModule roles = plugin.modules() == null ? null
                : plugin.modules().get("roles", com.nthcore.roles.RolesModule.class);
        if (roles == null) {
            return Math.max(-1, plugin.cfg().kits().integer("daily-limit", -1));
        }
        int best = -1;
        boolean any = false;
        for (String role : roles.effectiveRoles(player.getUniqueId())) {
            String path = "role-limits." + role;
            if (!plugin.cfg().kits().has(path)) {
                continue;
            }
            any = true;
            int value = plugin.cfg().kits().integer(path, -1);
            if (value < 0) {
                return -1;
            }
            best = Math.max(best, value);
        }
        if (!any) {
            return Math.max(-1, plugin.cfg().kits().integer("daily-limit", -1));
        }
        return best;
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
        int dailyLimit = dailyLimit(player);
        java.time.LocalDate today = java.time.LocalDate.now();
        int usedToday = usedDaily(player);
        if (dailyLimit >= 0 && usedToday >= dailyLimit) {
            plugin.msg().send(player, "kits.daily-limit", "limit", dailyLimit);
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
        if (dailyLimit >= 0) {
            plugin.prefs().set(player.getUniqueId(), "kitlimit.day", today.toString());
            plugin.prefs().set(player.getUniqueId(), "kitlimit.count", String.valueOf(usedToday + 1));
        }
        plugin.msg().send(player, "kits.received", "kit", Text.plain(kit.name()));
        com.nthcore.core.Fx.success(player);
        return true;
    }

    private static int parseIntSafe(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Nombre de kits deja recuperes aujourd'hui. */
    public int usedDaily(Player player) {
        String storedDay = plugin.prefs().get(player.getUniqueId(), "kitlimit.day", "");
        if (!storedDay.equals(java.time.LocalDate.now().toString())) {
            return 0;
        }
        return parseIntSafe(plugin.prefs().get(player.getUniqueId(), "kitlimit.count", "0"));
    }

    /** Kits restants aujourd'hui, ou -1 si illimite. */
    public int remainingDaily(Player player) {
        int limit = dailyLimit(player);
        if (limit < 0) {
            return -1;
        }
        return Math.max(0, limit - usedDaily(player));
    }

    /** Affiche le kit porte sur un mannequin (ArmorStand) devant le joueur. */
    public boolean showMannequin(Player player, KitDef kit) {
        org.bukkit.Location loc = player.getLocation().clone();
        org.bukkit.util.Vector direction = loc.getDirection().setY(0);
        if (direction.lengthSquared() < 0.01D) {
            direction = new org.bukkit.util.Vector(0, 0, 1);
        }
        loc.add(direction.normalize().multiply(1.6D));
        loc.setYaw(player.getLocation().getYaw() + 180F);
        loc.setPitch(0F);
        if (loc.getWorld() == null) {
            return false;
        }
        if (!loc.getBlock().isPassable() || !loc.clone().add(0, 1, 0).getBlock().isPassable()) {
            return false;
        }
        org.bukkit.entity.ArmorStand stand;
        try {
            stand = loc.getWorld().spawn(loc,
                    org.bukkit.entity.ArmorStand.class, entity -> {
                        entity.setArms(true);
                        entity.setBasePlate(false);
                        entity.setInvulnerable(true);
                        entity.setGravity(false);
                        entity.setPersistent(false);
                        entity.setCustomName(Text.color(kit.name()));
                        entity.setCustomNameVisible(true);
                    });
        } catch (RuntimeException e) {
            return false;
        }
        ItemStack mainHand = null;
        ItemStack offHand = null;
        var equipment = stand.getEquipment();
        for (ItemStack item : kit.items()) {
            String name = item.getType().name();
            if (equipment == null) {
                break;
            }
            if (name.endsWith("_HELMET") || name.equals("CARVED_PUMPKIN") || name.equals("PLAYER_HEAD")) {
                if (equipment.getHelmet() == null) {
                    equipment.setHelmet(item.clone());
                }
            } else if (name.endsWith("_CHESTPLATE") || name.equals("ELYTRA")) {
                if (equipment.getChestplate() == null) {
                    equipment.setChestplate(item.clone());
                }
            } else if (name.endsWith("_LEGGINGS")) {
                if (equipment.getLeggings() == null) {
                    equipment.setLeggings(item.clone());
                }
            } else if (name.endsWith("_BOOTS")) {
                if (equipment.getBoots() == null) {
                    equipment.setBoots(item.clone());
                }
            } else if (name.equals("SHIELD") || name.equals("TOTEM_OF_UNDYING")) {
                if (offHand == null) {
                    offHand = item.clone();
                }
            } else if (isHandItem(name)) {
                if (mainHand == null) {
                    mainHand = item.clone();
                } else if (offHand == null) {
                    offHand = item.clone();
                }
            }
        }
        if (equipment != null) {
            if (mainHand != null) {
                equipment.setItemInMainHand(mainHand);
            }
            if (offHand != null) {
                equipment.setItemInOffHand(offHand);
            }
        }
        int seconds = Math.max(3, plugin.cfg().kits().integer("mannequin-seconds", 20));
        plugin.later(() -> {
            if (stand.isValid()) {
                stand.remove();
            }
        }, seconds * 20L);
        com.nthcore.core.Fx.success(player);
        return true;
    }

    private static boolean isHandItem(String name) {
        return name.endsWith("_SWORD") || name.endsWith("_AXE") || name.endsWith("_PICKAXE")
                || name.endsWith("_SHOVEL") || name.endsWith("_HOE") || name.endsWith("_SPEAR")
                || name.equals("BOW") || name.equals("CROSSBOW") || name.equals("TRIDENT") || name.equals("MACE");
    }
}
