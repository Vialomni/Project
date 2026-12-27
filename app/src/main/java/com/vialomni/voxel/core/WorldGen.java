package com.vialomni.voxel.core;

/** Tohuma bağlı, belirlenimci dünya üretimi. Her chunk diğerlerinden bağımsız üretilir. */
public final class WorldGen {
    public static final int SEA = 0;
    private final long seed;
    private final Noise land, hills, rock, caveA, caveB, patch;

    public WorldGen(long seed) {
        this.seed = seed;
        land = new Noise(seed);
        hills = new Noise(seed + 1);
        rock = new Noise(seed + 2);
        caveA = new Noise(seed + 3);
        caveB = new Noise(seed + 4);
        patch = new Noise(seed + 5);
    }

    public int height(int x, int z) {
        float base = land.fbm(x / 220f, z / 220f, 4) * 22 + 6;
        float m = Math.max(0, hills.fbm(x / 140f, z / 140f, 3));
        return (int) Math.floor(base + m * m * 70);
    }

    private long hash(int x, int y, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return (h ^ (h >>> 31)) >>> 1;
    }

    private byte rockAt(int x, int y, int z) {
        float n = rock.get(x / 70f, y / 24f, z / 70f);
        if (y < -40 + n * 20) return Blocks.BASALT;
        if (n > 0.18f) return Blocks.GRANITE;
        if (n < -0.12f) return hash(x >> 1, y, z >> 1) % 14 == 0 ? Blocks.FLINT_LIMESTONE : Blocks.LIMESTONE;
        return Blocks.STONE;
    }

    private byte ground(int x, int y, int z, int h) {
        if (y > h) return y <= SEA ? Blocks.WATER : Blocks.AIR;
        int depth = h - y;
        if (depth > 3) return rockAt(x, y, z);
        float p = patch.get(x / 18f, 0.5f, z / 18f);
        if (h <= SEA + 1) {
            if (p > 0.25f) return Blocks.CLAY;
            if (p < -0.2f) return hash(x, y, z) % 6 == 0 ? Blocks.FLINT_GRAVEL : Blocks.GRAVEL;
            return Blocks.SAND;
        }
        if (h > 38) return depth == 0 && h > 46 ? Blocks.SNOW : rockAt(x, y, z);
        if (p < -0.42f) return hash(x, y, z) % 6 == 0 ? Blocks.FLINT_GRAVEL : Blocks.GRAVEL;
        return depth == 0 ? Blocks.GRASS : Blocks.DIRT;
    }

    /** out: 4096 blok, indeks = x | z&lt;&lt;4 | y&lt;&lt;8 */
    public void generate(int cx, int cy, int cz, byte[] out) {
        int ox = cx * 16, oy = cy * 16, oz = cz * 16;
        int[] heights = new int[256];
        int max = Integer.MIN_VALUE;
        for (int z = 0; z < 16; z++)
            for (int x = 0; x < 16; x++) {
                int h = height(ox + x, oz + z);
                heights[x | z << 4] = h;
                max = Math.max(max, h);
            }
        if (oy > max + 10 && oy > SEA) {
            java.util.Arrays.fill(out, Blocks.AIR);
            return;
        }
        // Mağara gürültüsü 4 blokta bir örneklenir, arası doğrusal doldurulur.
        float[] a = null, b = null;
        if (oy <= max) {
            a = new float[125];
            b = new float[125];
            for (int i = 0; i < 125; i++) {
                float x = ox + (i % 5) * 4, z = oz + (i / 5 % 5) * 4, y = oy + (i / 25) * 4;
                a[i] = caveA.get(x / 36f, y / 24f, z / 36f);
                b[i] = caveB.get(x / 36f, y / 24f, z / 36f);
            }
        }
        for (int y = 0; y < 16; y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++) {
                    int h = heights[x | z << 4];
                    int wy = oy + y;
                    byte block = ground(ox + x, wy, oz + z, h);
                    // Deniz altında yüzeye yakın mağara açılmaz; su akışı henüz yok.
                    if (a != null && wy <= h && (h > SEA + 1 || wy < h - 6)) {
                        float u = sample(a, x, y, z), v = sample(b, x, y, z);
                        if (u * u + v * v < 0.008f) block = Blocks.AIR;
                    }
                    // Yerdeki taş ve çakmaktaşı; altı aynı chunk'ta katı olmalı.
                    if (block == Blocks.AIR && wy == h + 1 && h > SEA && y > 0) {
                        int below = out[x | z << 4 | (y - 1) << 8];
                        if (below == Blocks.GRASS || below == Blocks.SAND || below == Blocks.GRAVEL) {
                            long r = hash(ox + x, 999, oz + z) % 1000;
                            if (r < 22) block = Blocks.LOOSE_STONE;
                            else if (r < 34) block = Blocks.LOOSE_FLINT;
                            else if (r < 180 && below == Blocks.GRASS) block = Blocks.TALL_GRASS;
                            else if (r < 190 && below == Blocks.GRASS) block = Blocks.BERRY_BUSH;
                        }
                    }
                    out[x | z << 4 | y << 8] = block;
                }
        trees(ox, oy, oz, out);
    }

    /** generate() ile aynı mağara kuralı, tek blok için. */
    public boolean carved(int x, int y, int z, int h) {
        if (y > h || h <= SEA + 1 && y >= h - 6) return false;
        float[] a = new float[8], b = new float[8];
        for (int i = 0; i < 8; i++) {
            float px = (x & ~3) + (i & 1) * 4, pz = (z & ~3) + (i >> 1 & 1) * 4, py = (y & ~3) + (i >> 2) * 4;
            a[i] = caveA.get(px / 36f, py / 24f, pz / 36f);
            b[i] = caveB.get(px / 36f, py / 24f, pz / 36f);
        }
        float u = trilinear(a, x & 3, y & 3, z & 3), v = trilinear(b, x & 3, y & 3, z & 3);
        return u * u + v * v < 0.008f;
    }

    private static float trilinear(float[] g, int x, int y, int z) {
        float fx = x / 4f, fy = y / 4f, fz = z / 4f;
        float c00 = g[0] + (g[1] - g[0]) * fx, c01 = g[2] + (g[3] - g[2]) * fx;
        float c10 = g[4] + (g[5] - g[4]) * fx, c11 = g[6] + (g[7] - g[6]) * fx;
        float c0 = c00 + (c01 - c00) * fz, c1 = c10 + (c11 - c10) * fz;
        return c0 + (c1 - c0) * fy;
    }

    private static float sample(float[] g, int x, int y, int z) {
        int i = (x >> 2) + (z >> 2) * 5 + (y >> 2) * 25;
        float fx = (x & 3) / 4f, fy = (y & 3) / 4f, fz = (z & 3) / 4f;
        float c00 = g[i] + (g[i + 1] - g[i]) * fx;
        float c01 = g[i + 5] + (g[i + 6] - g[i + 5]) * fx;
        float c10 = g[i + 25] + (g[i + 26] - g[i + 25]) * fx;
        float c11 = g[i + 30] + (g[i + 31] - g[i + 30]) * fx;
        float c0 = c00 + (c01 - c00) * fz, c1 = c10 + (c11 - c10) * fz;
        return c0 + (c1 - c0) * fy;
    }

    private void trees(int ox, int oy, int oz, byte[] out) {
        for (int gx = Math.floorDiv(ox - 2, 8); gx <= Math.floorDiv(ox + 17, 8); gx++)
            for (int gz = Math.floorDiv(oz - 2, 8); gz <= Math.floorDiv(oz + 17, 8); gz++) {
                long r = hash(gx, 1234, gz);
                if (r % 3 != 0) continue;
                int x = gx * 8 + (int) ((r >> 8) % 6), z = gz * 8 + (int) ((r >> 16) % 6);
                int h = height(x, z);
                if (h <= SEA + 1 || h > 34 || patch.get(x / 18f, 0.5f, z / 18f) < -0.42f) continue;
                int top = h + 4 + (int) ((r >> 24) % 3);
                if (top + 2 < oy || h > oy + 15) continue;
                for (int y = top - 2; y <= top + 1; y++) {
                    int rad = y >= top ? 1 : 2;
                    for (int dx = -rad; dx <= rad; dx++)
                        for (int dz = -rad; dz <= rad; dz++)
                            if (Math.abs(dx) != rad || Math.abs(dz) != rad)
                                put(out, x + dx - ox, y - oy, z + dz - oz, Blocks.LEAVES);
                }
                for (int y = h + 1; y <= top; y++) put(out, x - ox, y - oy, z - oz, Blocks.LOG);
            }
    }

    private static void put(byte[] out, int x, int y, int z, byte block) {
        if (x < 0 || y < 0 || z < 0 || x > 15 || y > 15 || z > 15) return;
        int i = x | z << 4 | y << 8;
        if (out[i] == Blocks.AIR || Blocks.loose(out[i]) || block == Blocks.LOG) out[i] = block;
    }
}
