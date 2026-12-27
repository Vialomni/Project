package com.vialomni.voxel.core;

import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Her sütunun en üst katı bloğu: üretilen arazi ve oyuncunun değişiklikleri.
 * Chunk yüklü olmasa da bilinir, böylece derin kuyular ve yüksek damlar doğru aydınlanır.
 */
public final class Sky {
    private final WorldGen gen;
    private final SaveData save;
    private final ConcurrentHashMap<Long, int[]> tiles = new ConcurrentHashMap<>();

    public Sky(WorldGen gen, SaveData save) {
        this.gen = gen;
        this.save = save;
    }

    private static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    private int[] tile(int tx, int tz) {
        return tiles.computeIfAbsent(key(tx, tz), k -> {
            int[] t = new int[256];
            for (int i = 0; i < 256; i++) t[i] = compute(tx * 16 + i % 16, tz * 16 + i / 16);
            return t;
        });
    }

    public int top(int x, int z) { return tile(x >> 4, z >> 4)[(x & 15) + (z & 15) * 16]; }

    /** x0,z0'dan başlayan n*n sütun. */
    public void fill(int x0, int z0, int n, int[] out) {
        for (int tz = z0 >> 4; tz <= (z0 + n - 1) >> 4; tz++)
            for (int tx = x0 >> 4; tx <= (x0 + n - 1) >> 4; tx++) {
                int[] t = tile(tx, tz);
                for (int z = Math.max(z0, tz * 16); z < Math.min(z0 + n, tz * 16 + 16); z++)
                    for (int x = Math.max(x0, tx * 16); x < Math.min(x0 + n, tx * 16 + 16); x++)
                        out[x - x0 + (z - z0) * n] = t[(x & 15) + (z & 15) * 16];
            }
    }

    /** Bloğu değişen sütunu yeniden hesaplar. */
    public void update(int x, int z) {
        tile(x >> 4, z >> 4)[(x & 15) + (z & 15) * 16] = compute(x, z);
    }

    private int compute(int x, int z) {
        int h = gen.height(x, z), natural = h;
        while (gen.carved(x, natural, z, h)) natural--;
        TreeMap<Integer, Byte> edits = save.column(x, z);
        if (edits == null) return natural;
        int y = Math.max(natural, edits.lastKey());
        for (; y > natural - 2000; y--) {
            Byte e = edits.get(y);
            if (e != null ? Blocks.solid(e) : y <= natural && !gen.carved(x, y, z, h)) break;
        }
        return y;
    }
}
