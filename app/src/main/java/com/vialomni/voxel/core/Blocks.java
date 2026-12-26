package com.vialomni.voxel.core;

/** Blok kimlikleri ve her yüzün hangi doku katmanını kullandığı. */
public final class Blocks {
    public static final byte AIR = 0, GRASS = 1, DIRT = 2, STONE = 3, GRANITE = 4, BASALT = 5,
            LIMESTONE = 6, FLINT_LIMESTONE = 7, SAND = 8, GRAVEL = 9, FLINT_GRAVEL = 10,
            CLAY = 11, WATER = 12, LOG = 13, LEAVES = 14, SNOW = 15,
            LOOSE_STONE = 16, LOOSE_FLINT = 17;
    public static final int COUNT = 18;
    /** Doku katmanları: 1..15 blok kimliğiyle aynı, ek olarak aşağıdakiler. */
    public static final int TEX_GRASS_SIDE = 18, TEX_LOG_TOP = 19, TEX_COUNT = 20;

    private Blocks() {}

    /** Yerde duran küçük parçalar: tam küp değildir. */
    public static boolean loose(int block) { return block == LOOSE_STONE || block == LOOSE_FLINT; }

    /** Çarpışılan ve arkasını kapatan tam küp. */
    public static boolean solid(int block) { return block != AIR && block != WATER && !loose(block); }

    /** face: 0=-X 1=+X 2=-Y 3=+Y 4=-Z 5=+Z */
    public static int texture(int block, int face) {
        if (block == GRASS) return face == 3 ? GRASS : face == 2 ? DIRT : TEX_GRASS_SIDE;
        if (block == LOG && (face == 2 || face == 3)) return TEX_LOG_TOP;
        if (block == LOOSE_STONE) return STONE;
        return block;
    }
}
