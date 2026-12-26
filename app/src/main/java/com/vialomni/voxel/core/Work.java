package com.vialomni.voxel.core;

/**
 * Yerde yapılan iş: taş yontma (8x8 levhadan parça kopar) ya da kil şekillendirme
 * (katman katman ekle). Bit = x + z*8.
 */
public final class Work {
    public static final int CLAY_COST = 4, CLAY_LAYERS = 4;

    public final boolean clay;
    public final int material, kind;
    public final long[] layers = new long[CLAY_LAYERS];

    public Work(boolean clay, int material, int kind) {
        this.clay = clay;
        this.material = material;
        this.kind = kind;
        if (!clay) layers[0] = -1L;
    }

    /** Katmanın bitmiş hali. */
    public long target(int layer) {
        long mask = 0;
        for (int z = 0; z < 8; z++)
            for (int x = 0; x < 8; x++) {
                boolean on;
                if (!clay) on = Items.SHAPES[kind][z].charAt(x) == '#';
                else {
                    on = x >= 1 && x <= 6 && z >= 1 && z <= 6;          // çömlek tabanı
                    if (layer > 0) on &= x == 1 || x == 6 || z == 1 || z == 6;   // duvar
                }
                if (on) mask |= 1L << (x + z * 8);
            }
        return mask;
    }

    /** Üzerinde çalışılan katman; bittiyse -1. */
    public int layer() {
        for (int i = 0; i < (clay ? CLAY_LAYERS : 1); i++) if (layers[i] != target(i)) return i;
        return -1;
    }

    /** Yontmada tek parça kopar; kilde 2x2'lik alan eklenir. Değiştiyse true. */
    public boolean tap(int x, int z) {
        int i = layer();
        if (i < 0 || x < 0 || z < 0 || x > 7 || z > 7) return false;
        long before = layers[i];
        if (clay) {
            long brush = 0x303L << ((x & 6) + (z & 6) * 8);
            layers[i] |= brush & target(i);
        } else layers[i] &= ~(1L << (x + z * 8) & ~target(i));
        return layers[i] != before;
    }
}
