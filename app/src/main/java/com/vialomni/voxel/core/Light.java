package com.vialomni.voxel.core;

/** Meşale ve ateş ışığı: kaynaklardan boş hücrelere yayılır, her adımda 1 azalır. */
public final class Light {
    private static final int M = 15, S = 16 + 2 * M;

    private Light() {}

    public static boolean emits(byte[] blocks) {
        for (byte b : blocks) if (Blocks.light(b) > 0) return true;
        return false;
    }

    /**
     * near: chunk ve 26 komşusu (x + z*3 + y*9), her biri 4096 blok.
     * Sonuç Mesher ile aynı düzende 18x18x18.
     */
    public static byte[] compute(byte[][] near) {
        byte[] blocks = new byte[S * S * S], level = new byte[S * S * S];
        @SuppressWarnings("unchecked")
        java.util.ArrayList<Integer>[] queue = new java.util.ArrayList[16];
        for (int i = 0; i < 16; i++) queue[i] = new java.util.ArrayList<>();
        for (int y = 0; y < S; y++)
            for (int z = 0; z < S; z++)
                for (int x = 0; x < S; x++) {
                    int wx = x - M + 16, wy = y - M + 16, wz = z - M + 16;
                    byte b = near[(wx >> 4) + (wz >> 4) * 3 + (wy >> 4) * 9]
                            [(wx & 15) | (wz & 15) << 4 | (wy & 15) << 8];
                    int i = x + z * S + y * S * S;
                    blocks[i] = b;
                    int l = Blocks.light(b);
                    if (l > 0) {
                        level[i] = (byte) l;
                        queue[l].add(i);
                    }
                }
        int[] step = {1, -1, S, -S, S * S, -S * S};
        for (int l = 15; l > 1; l--)
            for (int at : queue[l]) {
                int x = at % S, z = at / S % S, y = at / S / S;
                int[] p = {x, x, z, z, y, y};
                for (int f = 0; f < 6; f++) {
                    if ((f & 1) == 0 ? p[f] == S - 1 : p[f] == 0) continue;
                    int n = at + step[f];
                    if (level[n] >= l - 1 || Blocks.solid(blocks[n])) continue;
                    level[n] = (byte) (l - 1);
                    queue[l - 1].add(n);
                }
            }
        byte[] out = new byte[Mesher.P * Mesher.P * Mesher.P];
        for (int y = -1; y <= 16; y++)
            for (int z = -1; z <= 16; z++)
                for (int x = -1; x <= 16; x++)
                    out[Mesher.index(x, y, z)] = level[x + M + (z + M) * S + (y + M) * S * S];
        return out;
    }
}
