package com.churos.schematics;

import com.churos.ChurosSMP;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sauvegarde une selection en .schem, par lots, puis ecrit le fichier en
 * dehors du thread principal. La selection reste en memoire du serveur.
 */
public final class SchematicSaver {

    private final ChurosSMP plugin;
    private BukkitTask task;
    private boolean running;

    public SchematicSaver(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public boolean isRunning() {
        return running;
    }

    public void cancel() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        running = false;
    }

    public boolean start(Player player, String name, Location first, Location second, File target) {
        if (running) {
            return false;
        }
        if (first == null || second == null || first.getWorld() == null
                || !first.getWorld().equals(second.getWorld())) {
            plugin.msg().send(player, "schem.save.need-pos");
            return false;
        }
        World world = first.getWorld();
        int minX = Math.min(first.getBlockX(), second.getBlockX());
        int minY = Math.min(first.getBlockY(), second.getBlockY());
        int minZ = Math.min(first.getBlockZ(), second.getBlockZ());
        int maxX = Math.max(first.getBlockX(), second.getBlockX());
        int maxY = Math.max(first.getBlockY(), second.getBlockY());
        int maxZ = Math.max(first.getBlockZ(), second.getBlockZ());
        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        int length = maxZ - minZ + 1;
        long volume = (long) width * (long) height * (long) length;
        long maxBlocks = plugin.cfg().main().integer("schematics.max-save-blocks", 500_000);
        if (width > Short.MAX_VALUE || height > Short.MAX_VALUE || length > Short.MAX_VALUE) {
            plugin.msg().send(player, "schem.save.too-big", "blocks", volume, "max", maxBlocks);
            return false;
        }
        if (volume > maxBlocks) {
            plugin.msg().send(player, "schem.save.too-big", "blocks", volume, "max", maxBlocks);
            return false;
        }
        if (volume <= 0 || volume > Integer.MAX_VALUE - 8) {
            plugin.msg().send(player, "schem.save.too-big", "blocks", volume, "max", maxBlocks);
            return false;
        }

        Map<String, Integer> paletteIndex = new HashMap<>();
        List<String> palette = new ArrayList<>();
        int[] blocks = new int[(int) volume];
        int[] cursor = {0};
        int perTick = Math.max(4000,
                plugin.cfg().main().integer("schematics.blocks-per-tick", 4000) * 5);
        int finalDataVersion = 0;

        this.running = true;
        plugin.msg().sendRaw(player, plugin.msg().prefix() + "&7Sauvegarde de &f" + name
                + " &7en cours... &8(" + volume + " blocs)");

        this.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.isEnabled()) {
                cancel();
                return;
            }
            int visited = 0;
            while (visited < perTick && cursor[0] < volume) {
                visited++;
                int index = cursor[0]++;
                int x = index % width;
                int z = (index / width) % length;
                int y = index / (width * length);
                Block block = world.getBlockAt(minX + x, minY + y, minZ + z);
                String state = block.getBlockData().getAsString();
                int paletteSlot = paletteIndex.computeIfAbsent(state, key -> {
                    palette.add(key);
                    return palette.size() - 1;
                });
                blocks[index] = paletteSlot;
            }
            if (cursor[0] < volume) {
                return;
            }
            cancel();
            Schematic schematic = new Schematic(width, height, length, palette, blocks, finalDataVersion);
            plugin.async(() -> {
                try {
                    SchematicIO.write(target, schematic);
                    plugin.sync(() -> plugin.msg().send(player, "schem.save.done",
                            "name", name, "blocks", volume));
                } catch (IOException e) {
                    plugin.getLogger().warning("Sauvegarde de schematique impossible : " + e.getMessage());
                    plugin.sync(() -> plugin.msg().sendRaw(player, plugin.msg().prefix()
                            + "&cSauvegarde impossible : &f" + e.getMessage()));
                }
            });
        }, 1L, 1L);
        return true;
    }
}
