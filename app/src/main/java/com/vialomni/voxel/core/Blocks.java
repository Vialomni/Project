package com.vialomni.voxel.core;

/** Blok kimlikleri ve her yüzün hangi doku katmanını kullandığı. */
public final class Blocks {
    public static final byte AIR = 0, GRASS = 1, DIRT = 2, STONE = 3, GRANITE = 4, BASALT = 5,
            LIMESTONE = 6, FLINT_LIMESTONE = 7, SAND = 8, GRAVEL = 9, FLINT_GRAVEL = 10,
            CLAY = 11, WATER = 12, LOG = 13, LEAVES = 14, SNOW = 15,
            LOOSE_STONE = 16, LOOSE_FLINT = 17,
            TALL_GRASS = 18, CHEST = 19,
            BERRY_BUSH = 20, BUSH = 21,
            CAMPFIRE = 22, CAMPFIRE_LIT = 23, TORCH = 24,
            KNAP = 25, CLAYFORM = 26, RAW_POT = 27, KILN = 28, KILN_LIT = 29, POT = 30,
            FARMLAND = 31, WHEAT = 32, CARROTS = 36;       // ekinler: her biri 4 aşama
    public static final int COUNT = 40;
    /** Doku katmanları: 1..15 blok kimliğiyle aynı, ek olarak aşağıdakiler. */
    public static final int TEX_GRASS_SIDE = 40, TEX_LOG_TOP = 41, TEX_CHEST_TOP = 42, TEX_FLAME = 43, TEX_COUNT = 44;

    private Blocks() {}

    /** Yerde duran küçük parçalar: tam küp değildir. */
    public static boolean loose(int block) { return block == LOOSE_STONE || block == LOOSE_FLINT || block == TALL_GRASS || bush(block)
            || block == CAMPFIRE || block == CAMPFIRE_LIT || block >= TORCH && block <= POT
            || block >= WHEAT && block < CARROTS + 4; }

    /** Bloğun yaydığı ışık, 0..15. */
    public static int light(int block) { return block == CAMPFIRE_LIT ? 15 : block == KILN_LIT ? 14 : block == TORCH ? 13 : 0; }

    public static boolean bush(int block) { return block == BERRY_BUSH || block == BUSH; }

    /** Çarpışılan ve arkasını kapatan tam küp. */
    public static boolean solid(int block) { return block != AIR && block != WATER && !loose(block); }

    /** face: 0=-X 1=+X 2=-Y 3=+Y 4=-Z 5=+Z */
    public static int texture(int block, int face) {
        if (block == GRASS) return face == 3 ? GRASS : face == 2 ? DIRT : TEX_GRASS_SIDE;
        if (block == LOG && (face == 2 || face == 3)) return TEX_LOG_TOP;
        if (block == CHEST && face == 3) return TEX_CHEST_TOP;
        if (block == FARMLAND && face != 3) return DIRT;
        if (block == LOOSE_STONE) return STONE;
        return block;
    }
}
