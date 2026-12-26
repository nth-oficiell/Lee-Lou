package com.churos.schematics;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Lecture et ecriture des schematiques au format Sponge (WorldEdit).
 *
 * <p>Lecture : v2 (Palette + BlockData) et v3 (Blocks.Palette + Blocks.Data).
 * Ecriture : v2, compatible WorldEdit et ChurosSMP.</p>
 */
public final class SchematicIO {

    private SchematicIO() {
    }

    /** Leve quand la schematique depasse la limite configuree. */
    public static final class TooBigException extends IOException {

        private static final long serialVersionUID = 1L;

        private final long blocks;
        private final long max;

        public TooBigException(long blocks, long max) {
            super("schematique trop volumineuse : " + blocks + " > " + max);
            this.blocks = blocks;
            this.max = max;
        }

        public long blocks() {
            return blocks;
        }

        public long max() {
            return max;
        }
    }

    public static Schematic read(File file, long maxBlocks) throws IOException {
        if (file == null || !file.isFile()) {
            throw new IOException("fichier introuvable");
        }
        Nbt.Compound root;
        try (BufferedInputStream buffered = new BufferedInputStream(new FileInputStream(file))) {
            buffered.mark(2);
            int first = buffered.read();
            int second = buffered.read();
            buffered.reset();
            try (DataInputStream in = new DataInputStream(
                    first == 0x1F && second == 0x8B ? new GZIPInputStream(buffered) : buffered)) {
                root = Nbt.read(in);
            }
        }

        Nbt.Compound blocksSection = root.getCompound("Blocks");
        Nbt.Compound paletteSection = root.getCompound("Palette");
        if (paletteSection == null && blocksSection != null) {
            paletteSection = blocksSection.getCompound("Palette");
        }
        byte[] data = root.getBytes("BlockData");
        if (data == null && blocksSection != null) {
            data = blocksSection.getBytes("Data");
        }

        int width = dimension(root, blocksSection, "Width");
        int height = dimension(root, blocksSection, "Height");
        int length = dimension(root, blocksSection, "Length");
        if (width <= 0 || height <= 0 || length <= 0
                || width > Short.MAX_VALUE || height > Short.MAX_VALUE || length > Short.MAX_VALUE) {
            throw new IOException("dimensions invalides");
        }
        long volume = (long) width * (long) height * (long) length;
        if (volume <= 0 || volume > Integer.MAX_VALUE - 8) {
            throw new IOException("volume invalide");
        }
        if (volume > maxBlocks) {
            throw new TooBigException(volume, maxBlocks);
        }

        Map<Integer, String> states = new HashMap<>();
        int maxIndex = -1;
        if (paletteSection != null) {
            for (Map.Entry<String, Object> entry : paletteSection.entrySet()) {
                if (!(entry.getValue() instanceof Number number)) {
                    continue;
                }
                int index = number.intValue();
                if (index < 0 || index > 65_535) {
                    continue;
                }
                states.put(index, entry.getKey());
                maxIndex = Math.max(maxIndex, index);
            }
        }
        List<String> palette = new ArrayList<>(Math.max(0, maxIndex + 1));
        for (int i = 0; i <= maxIndex; i++) {
            palette.add(states.getOrDefault(i, "minecraft:air"));
        }

        int[] blocks = new int[(int) volume];
        if (data != null && data.length > 0) {
            int cursor = 0;
            for (int i = 0; i < blocks.length; i++) {
                int[] decoded = readVarInt(data, cursor);
                if (decoded == null) {
                    break;
                }
                blocks[i] = decoded[0];
                cursor = decoded[1];
            }
        }

        try {
            return new Schematic(width, height, length, palette, blocks, root.getInt("DataVersion", 0));
        } catch (IllegalArgumentException e) {
            throw new IOException("schematique invalide", e);
        }
    }

    private static int dimension(Nbt.Compound root, Nbt.Compound section, String key) {
        int value = root.getInt(key, 0);
        if (value == 0 && section != null) {
            value = section.getInt(key, 0);
        }
        return value;
    }

    public static void write(File file, Schematic schematic) throws IOException {
        Nbt.Compound palette = new Nbt.Compound();
        for (int i = 0; i < schematic.palette().size(); i++) {
            palette.put(schematic.palette().get(i), i);
        }

        ByteArrayOutputStream data = new ByteArrayOutputStream(Math.max(64, schematic.blocks().length));
        for (int index : schematic.blocks()) {
            writeVarInt(data, Math.max(0, index));
        }

        Nbt.Compound root = new Nbt.Compound();
        root.put("Version", 2);
        root.put("DataVersion", schematic.dataVersion());
        root.put("Width", (short) schematic.width());
        root.put("Height", (short) schematic.height());
        root.put("Length", (short) schematic.length());
        root.put("Offset", new int[]{0, 0, 0});
        root.put("Palette", palette);
        root.put("BlockData", data.toByteArray());
        root.put("Metadata", new Nbt.Compound());

        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("dossier impossible a creer");
        }
        Path target = file.toPath();
        Path directory = parent == null ? target.toAbsolutePath().getParent() : parent.toPath();
        Path temporary = Files.createTempFile(directory, "schem-", ".tmp");
        try {
            try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(
                    new BufferedOutputStream(new FileOutputStream(temporary.toFile()))))) {
                Nbt.write(out, root);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailure) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static int[] readVarInt(byte[] data, int cursor) {
        int value = 0;
        int shift = 0;
        while (cursor < data.length && shift <= 28) {
            int current = data[cursor++] & 0xFF;
            value |= (current & 0x7F) << shift;
            if ((current & 0x80) == 0) {
                return new int[]{value, cursor};
            }
            shift += 7;
        }
        return null;
    }

    private static void writeVarInt(ByteArrayOutputStream out, int value) {
        int remaining = value;
        while ((remaining & ~0x7F) != 0) {
            out.write((remaining & 0x7F) | 0x80);
            remaining >>>= 7;
        }
        out.write(remaining);
    }
}
