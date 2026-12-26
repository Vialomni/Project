package com.vialomni.voxel.core;

/** Blok kimlikleri ve her yüzün hangi doku katmanını kullandığı. */
public final class Blocks {
    public static final byte AIR = 0, GRASS = 1, DIRT = 2, STONE = 3, GRANITE = 4, BASALT = 5,
            LIMESTONE = 6, FLINT_LIMESTONE = 7, SAND = 8, GRAVEL = 9, FLINT_GRAVEL = 10,
            CLAY = 11, WATER = 12, LOG = 13, LEAVES = 14, SNOW = 15;
    public static final int COUNT = 16;
    /** Doku katmanları: 1..15 blok kimliğiyle aynı, ek olarak aşağıdakiler. */
    public static final int TEX_GRASS_SIDE = 16, TEX_LOG_TOP = 17, TEX_COUNT = 18;

    private Blocks() {}

    /** İçinden geçilebilen ve arkasını göstermeyen: hava ve su. */
    public static boolean solid(int block) { return block != AIR && block != WATER; }

    /** Elle kırma süresi, saniye. */
    public static float hardness(int block) {
        switch (block) {
            case LEAVES: return 0.3f;
            case GRASS: case DIRT: case SAND: case GRAVEL: case FLINT_GRAVEL: case CLAY: case SNOW: return 0.6f;
            case LOG: return 1.5f;
            default: return 2.2f;
        }
    }

    /** face: 0=-X 1=+X 2=-Y 3=+Y 4=-Z 5=+Z */
    public static int texture(int block, int face) {
        if (block == GRASS) return face == 3 ? GRASS : face == 2 ? DIRT : TEX_GRASS_SIDE;
        if (block == LOG && (face == 2 || face == 3)) return TEX_LOG_TOP;
        return block;
    }
}
