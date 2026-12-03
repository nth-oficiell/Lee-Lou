package com.nthcore.schematics;

import java.util.List;

/**
 * Schematique chargee en memoire. Les blocs sont stockes sous forme
 * d'indices dans la palette, dans l'ordre WorldEdit : x, puis z, puis y.
 */
public record Schematic(int width, int height, int length, List<String> palette, int[] blocks, int dataVersion) {

    public Schematic {
        if (width <= 0 || height <= 0 || length <= 0) {
            throw new IllegalArgumentException("dimensions invalides");
        }
        palette = palette == null ? List.of() : List.copyOf(palette);
    }

    public long volume() {
        return (long) width * (long) height * (long) length;
    }

    public int blockCount() {
        return (int) Math.min(Integer.MAX_VALUE, volume());
    }

    public int indexAt(int x, int y, int z) {
        return (y * length + z) * width + x;
    }

    public String stateAt(int index) {
        int paletteIndex = blocks[index];
        if (paletteIndex < 0 || paletteIndex >= palette.size()) {
            return "minecraft:air";
        }
        String state = palette.get(paletteIndex);
        return state == null || state.isBlank() ? "minecraft:air" : state;
    }
}
