package com.churos.schematics;

import com.churos.ChurosSMP;
import com.churos.core.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Colle une schematique autour de la position du joueur, par petits lots
 * pour ne jamais bloquer le thread principal.
 *
 * <p>Par defaut les blocs d'air sont ignores afin de conserver le terrain ;
 * l'option {@code -a} les colle aussi.</p>
 */
public final class SchematicPaster {

    private final ChurosSMP plugin;
    private BukkitTask task;
    private String name;

    public SchematicPaster(ChurosSMP plugin) {
        this.plugin = plugin;
    }

    public boolean isRunning() {
        return task != null;
    }

    public String currentName() {
        return name;
    }

    public boolean start(Player player, String schematicName, Schematic schematic, boolean includeAir) {
        if (task != null) {
            return false;
        }
        World world = player.getWorld();
        Location origin = player.getLocation();
        int baseX = origin.getBlockX();
        int baseY = origin.getBlockY();
        int baseZ = origin.getBlockZ();
        int width = schematic.width();
        int height = schematic.height();
        int length = schematic.length();
        long volume = schematic.volume();

        BlockData[] compiled = compile(schematic.palette());
        int perTick = Math.max(1, plugin.cfg().main().integer("schematics.blocks-per-tick", 4000));
        int[] cursor = {0};
        int[] ticks = {0};
        long started = System.currentTimeMillis();
        this.name = schematicName;

        plugin.msg().send(player, "schem.paste.started",
                "name", schematicName, "blocks", schematic.blockCount());

        this.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.isEnabled()) {
                cancel();
                return;
            }
            int visited = 0;
            int lastChunkX = Integer.MIN_VALUE;
            int lastChunkZ = Integer.MIN_VALUE;
            while (visited < perTick && cursor[0] < volume) {
                visited++;
                int index = cursor[0]++;
                int x = index % width;
                int z = (index / width) % length;
                int y = index / (width * length);
                int paletteIndex = schematic.blocks()[index];
                BlockData data = paletteIndex >= 0 && paletteIndex < compiled.length
                        ? compiled[paletteIndex] : null;
                if (data == null) {
                    continue;
                }
                if (!includeAir && data.getMaterial().isAir()) {
                    continue;
                }
                int worldX = baseX + x;
                int worldY = baseY + y;
                int worldZ = baseZ + z;
                if (worldY < world.getMinHeight() || worldY >= world.getMaxHeight()) {
                    continue;
                }
                int chunkX = worldX >> 4;
                int chunkZ = worldZ >> 4;
                if (chunkX != lastChunkX || chunkZ != lastChunkZ) {
                    if (!world.isChunkLoaded(chunkX, chunkZ)) {
                        world.getChunkAt(chunkX, chunkZ);
                    }
                    lastChunkX = chunkX;
                    lastChunkZ = chunkZ;
                }
                Block block = world.getBlockAt(worldX, worldY, worldZ);
                block.setBlockData(data, false);
            }

            ticks[0]++;
            long done = cursor[0];
            if (player.isOnline() && ticks[0] % 20 == 0 && done < volume) {
                int percent = (int) Math.min(100L, done * 100L / Math.max(1L, volume));
                plugin.msg().actionBar(player, "schem.paste.progress",
                        "name", schematicName, "percent", percent,
                        "done", done, "total", volume);
            }

            if (done >= volume) {
                BukkitTask running = task;
                task = null;
                name = null;
                if (running != null) {
                    running.cancel();
                }
                plugin.msg().send(player, "schem.paste.done",
                        "name", schematicName, "time", Text.duration(System.currentTimeMillis() - started));
            }
        }, 1L, 1L);
        return true;
    }

    public void cancel() {
        if (task != null) {
            task.cancel();
            task = null;
            name = null;
        }
    }

    private BlockData[] compile(java.util.List<String> palette) {
        BlockData[] compiled = new BlockData[palette.size()];
        for (int i = 0; i < palette.size(); i++) {
            String state = palette.get(i);
            if (state == null || state.isBlank()) {
                continue;
            }
            try {
                String normalized = state.indexOf(':') < 0 ? "minecraft:" + state : state;
                compiled[i] = Bukkit.createBlockData(normalized);
            } catch (IllegalArgumentException ignored) {
                // Etat inconnu (bloc d'une version differente) : ignore.
            }
        }
        return compiled;
    }
}
