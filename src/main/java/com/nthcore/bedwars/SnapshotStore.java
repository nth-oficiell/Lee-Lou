package com.nthcore.bedwars;

import com.nthcore.NTHCore;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Base64;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Sauvegarde sur disque des inventaires d'avant-partie BedWars.
 *
 * <p>Une partie normale restaure et supprime l'entrée. Si le serveur crashe,
 * l'entrée reste et est restaurée automatiquement à la prochaine connexion du
 * joueur. Le fichier ne contient que des instantanés en attente.</p>
 */
public final class SnapshotStore {

    private static final String ROOT = "pending";

    private final NTHCore plugin;
    private final File file;
    private final YamlConfiguration yaml;

    public SnapshotStore(NTHCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "bedwars-inventories.yml");
        this.yaml = YamlConfiguration.loadConfiguration(file);
    }

    public void save(UUID uuid, Snapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        String path = ROOT + "." + uuid;
        try {
            yaml.set(path + ".contents", encode(snapshot.contents()));
            yaml.set(path + ".armor", encode(snapshot.armor()));
            yaml.set(path + ".offhand", encode(new ItemStack[]{snapshot.offhand()}));
            yaml.set(path + ".level", snapshot.level());
            yaml.set(path + ".exp", snapshot.exp());
            yaml.set(path + ".gameMode", snapshot.gameMode().name());
            yaml.set(path + ".allowFlight", snapshot.allowFlight());
            yaml.set(path + ".flying", snapshot.flying());
            yaml.set(path + ".health", snapshot.health());
            yaml.set(path + ".food", snapshot.food());
            Location location = snapshot.location();
            if (location != null && location.getWorld() != null) {
                yaml.set(path + ".location.world", location.getWorld().getName());
                yaml.set(path + ".location.x", location.getX());
                yaml.set(path + ".location.y", location.getY());
                yaml.set(path + ".location.z", location.getZ());
                yaml.set(path + ".location.yaw", location.getYaw());
                yaml.set(path + ".location.pitch", location.getPitch());
            }
            write();
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING,
                    "Impossible de sauvegarder l'inventaire BedWars de " + uuid, e);
        }
    }

    public Snapshot load(UUID uuid) {
        String path = ROOT + "." + uuid;
        if (!yaml.isConfigurationSection(path)) {
            return null;
        }
        try {
            ItemStack[] contents = decode(yaml.getString(path + ".contents", ""));
            ItemStack[] armor = decode(yaml.getString(path + ".armor", ""));
            ItemStack[] offhand = decode(yaml.getString(path + ".offhand", ""));
            Location location = null;
            String worldName = yaml.getString(path + ".location.world", "");
            World world = worldName.isBlank() ? null : Bukkit.getWorld(worldName);
            if (world != null) {
                location = new Location(world,
                        yaml.getDouble(path + ".location.x"),
                        yaml.getDouble(path + ".location.y"),
                        yaml.getDouble(path + ".location.z"),
                        (float) yaml.getDouble(path + ".location.yaw"),
                        (float) yaml.getDouble(path + ".location.pitch"));
            }
            GameMode mode;
            try {
                mode = GameMode.valueOf(yaml.getString(path + ".gameMode", "SURVIVAL"));
            } catch (IllegalArgumentException e) {
                mode = GameMode.SURVIVAL;
            }
            return new Snapshot(contents, armor, offhand.length > 0 ? offhand[0] : null,
                    yaml.getInt(path + ".level"), (float) yaml.getDouble(path + ".exp"),
                    location, mode,
                    yaml.getBoolean(path + ".allowFlight"),
                    yaml.getBoolean(path + ".flying"),
                    yaml.getDouble(path + ".health", 20D),
                    yaml.getInt(path + ".food", 20));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.WARNING,
                    "Impossible de relire l'inventaire BedWars de " + uuid, e);
            return null;
        }
    }

    public void remove(UUID uuid) {
        String path = ROOT + "." + uuid;
        if (!yaml.isConfigurationSection(path)) {
            return;
        }
        yaml.set(path, null);
        write();
    }

    public int pendingCount() {
        var section = yaml.getConfigurationSection(ROOT);
        return section == null ? 0 : section.getKeys(false).size();
    }

    /** Applique un instantané au joueur, sans dépendre d'une partie en cours. */
    public static void apply(Player player, Snapshot snapshot) {
        player.getInventory().setContents(Snapshot.copy(snapshot.contents()));
        player.getInventory().setArmorContents(Snapshot.copy(snapshot.armor()));
        player.getInventory().setItemInOffHand(Snapshot.copy(snapshot.offhand()));
        player.setLevel(snapshot.level());
        player.setExp(snapshot.exp());
        player.setGameMode(snapshot.gameMode());
        player.setAllowFlight(snapshot.allowFlight());
        player.setFlying(snapshot.allowFlight() && snapshot.flying());
        player.setFireTicks(0);
        player.setFallDistance(0F);
        player.setFoodLevel(Math.max(1, snapshot.food()));
        var attribute = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double max = attribute == null ? 20D : attribute.getValue();
        player.setHealth(Math.min(max, Math.max(1D, snapshot.health())));
        if (snapshot.location() != null && snapshot.location().getWorld() != null) {
            player.teleport(snapshot.location());
        }
    }

    private void write() {
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING,
                    "Impossible d'ecrire " + file.getName(), e);
        }
    }

    private static String encode(ItemStack[] items) throws IOException {
        ItemStack[] safe = items == null ? new ItemStack[0] : items;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream out = new BukkitObjectOutputStream(bytes)) {
            out.writeInt(safe.length);
            for (ItemStack item : safe) {
                out.writeObject(item);
            }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    private static ItemStack[] decode(String encoded) throws IOException {
        if (encoded == null || encoded.isBlank()) {
            return new ItemStack[0];
        }
        byte[] bytes = Base64.getDecoder().decode(encoded);
        try (BukkitObjectInputStream in = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            int length = in.readInt();
            ItemStack[] items = new ItemStack[Math.max(0, Math.min(length, 256))];
            for (int i = 0; i < items.length; i++) {
                items[i] = (ItemStack) in.readObject();
            }
            return items;
        } catch (ClassNotFoundException e) {
            throw new IOException("Objet d'inventaire inconnu", e);
        }
    }
}
