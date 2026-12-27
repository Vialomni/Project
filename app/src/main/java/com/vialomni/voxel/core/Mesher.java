package com.vialomni.voxel.core;

import java.util.Arrays;

/**
 * Greedy meshing + köşe gölgelendirmesi (AO).
 * Girdi 18x18x18: chunk ve çevresinden birer blok. Çıktı köşe başına 8 bayt:
 * x, y, z, yüz gölgesi, u, v, doku katmanı, güneş ışığı<<4 | blok ışığı.
 */
public final class Mesher {
    public static final int P = 18;
    private static final int[] STRIDE = {1, P * P, P};
    private static final int[] FACE_LIGHT = {170, 170, 120, 255, 210, 210};
    private static final int[] AO_LIGHT = {140, 180, 215, 255};

    private byte[] out = new byte[4096];
    private int size;
    private final long[] mask = new long[256];

    public static int index(int x, int y, int z) {
        return (x + 1) + (z + 1) * P + (y + 1) * P * P;
    }

    private byte[] glow;       // hücre başına güneş<<4 | blok ışığı; her yer açık gökse null
    private static final int OPEN = 0xF0, OPEN4 = 0xF0F0F0F0;
    private int cellLight;     // çapraz ve kutu modellerin ışığı

    public byte[] build(byte[] v) { return build(v, null); }

    public byte[] build(byte[] v, byte[] light) {
        glow = light;
        size = 0;
        for (int face = 0; face < 6; face++) {
            int a = face >> 1, s = (face & 1) == 0 ? -1 : 1;
            int ua = (a + 1) % 3, va = (a + 2) % 3;
            for (int d = 0; d < 16; d++) {
                for (int j = 0; j < 16; j++)
                    for (int i = 0; i < 16; i++) {
                        int at = index(0, 0, 0) + d * STRIDE[a] + i * STRIDE[ua] + j * STRIDE[va];
                        int block = v[at], n = at + s * STRIDE[a];
                        long key = 0;
                        int lit = OPEN4;
                        // Su altındaki zemin de görünsün diye suya bakan katı yüzler de çizilir.
                        if (block != Blocks.AIR && !Blocks.loose(block) && !Blocks.solid(v[n])
                                && !(block == Blocks.WATER && v[n] == Blocks.WATER)) {
                            int u = STRIDE[ua], w = STRIDE[va];
                            int ao = ao(v, n, -u, -w) | ao(v, n, u, -w) << 2
                                    | ao(v, n, u, w) << 4 | ao(v, n, -u, w) << 6;
                            key = block | ao << 8;
                            if (glow != null)
                                lit = corner(v, n, -u, -w) | corner(v, n, u, -w) << 8
                                        | corner(v, n, u, w) << 16 | corner(v, n, -u, w) << 24;
                            key |= (lit & 0xFFFFFFFFL) << 16;
                        }
                        mask[i + j * 16] = key;
                    }
                for (int j = 0; j < 16; j++)
                    for (int i = 0; i < 16; ) {
                        long key = mask[i + j * 16];
                        if (key == 0) { i++; continue; }
                        int w = 1, h = 1;
                        int ao = (int) (key >> 8) & 255, lit = (int) (key >>> 16);
                        // Yalnızca gölgesi düz olan yüzler birleştirilir.
                        if (ao == (ao & 3) * 0x55 && lit == (lit & 255) * 0x01010101) {
                            while (i + w < 16 && mask[i + w + j * 16] == key) w++;
                            grow:
                            while (j + h < 16) {
                                for (int k = 0; k < w; k++)
                                    if (mask[i + k + (j + h) * 16] != key) break grow;
                                h++;
                            }
                        }
                        for (int y = 0; y < h; y++)
                            Arrays.fill(mask, i + (j + y) * 16, i + w + (j + y) * 16, 0);
                        quad(face, a, ua, va, d + (s > 0 ? 1 : 0), i, j, w, h, (int) key & 255, ao, lit);
                        i += w;
                    }
            }
        }
        for (int y = 0; y < 16; y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++) {
                    int block = v[index(x, y, z)];
                    if (!Blocks.loose(block)) continue;
                    cellLight = glow == null ? OPEN : glow[index(x, y, z)] & 255;
                    if (block == Blocks.TALL_GRASS || Blocks.bush(block) || Farming.crop(block)) cross(x, y, z, block);
                    else if (block == Blocks.TORCH) torch(x, y, z);
                    else if (block == Blocks.CAMPFIRE || block == Blocks.CAMPFIRE_LIT) campfire(x, y, z, block);
                    else if (block == Blocks.RAW_POT || block == Blocks.POT) pot(x, y, z, block);
                    else if (block == Blocks.KILN || block == Blocks.KILN_LIT) kiln(x, y, z, block);
                    else if (block != Blocks.KNAP && block != Blocks.CLAYFORM) pebble(x, y, z, block);
                }
        return Arrays.copyOf(out, size);
    }

    /** Yerdeki taş ve çakmaktaşı. */
    private void pebble(int x, int y, int z, int block) {
        box(x, y, z, 2, 0, 2, 6, block == Blocks.LOOSE_STONE ? 2 : 1, 6, Blocks.texture(block, 0), false);
    }

    private void torch(int x, int y, int z) {
        box(x, y, z, 3, 0, 3, 5, 5, 5, Blocks.LOG, false);
        box(x, y, z, 3, 5, 3, 5, 7, 5, Blocks.TEX_FLAME, true);
    }

    private void pot(int x, int y, int z, int block) {
        box(x, y, z, 2, 0, 2, 6, 4, 6, block, false);
        box(x, y, z, 3, 4, 3, 5, 5, 5, block, false);
    }

    /** Odun ve saman yığını. */
    private void kiln(int x, int y, int z, int block) {
        box(x, y, z, 1, 0, 1, 7, 2, 7, Blocks.LOG, false);
        box(x, y, z, 1, 2, 1, 7, 4, 7, Blocks.KILN, false);
        if (block == Blocks.KILN_LIT) cross(x, y, z, Blocks.TEX_FLAME);
    }

    /** Taş halka, çapraz iki odun; sönükken saman, yanarken alev. */
    private void campfire(int x, int y, int z, int block) {
        int[][] stones = {{0, 2}, {0, 5}, {7, 2}, {7, 5}, {2, 0}, {5, 0}, {2, 7}, {5, 7}};
        for (int[] s : stones) box(x, y, z, s[0], 0, s[1], s[0] + 1, 1, s[1] + 1, Blocks.STONE, false);
        box(x, y, z, 1, 0, 3, 7, 1, 5, Blocks.LOG, false);
        box(x, y, z, 3, 1, 1, 5, 2, 7, Blocks.LOG, false);
        if (block == Blocks.CAMPFIRE) box(x, y, z, 2, 2, 2, 6, 3, 6, Blocks.CHEST, false);
        else cross(x, y, z, Blocks.TEX_FLAME);
    }

    /** Alt yüzü olmayan küçük kutu. Koordinatlar blok içinde 1/8. */
    private void box(int x, int y, int z, int x0, int y0, int z0, int x1, int y1, int z1,
                     int layer, boolean bright) {
        int[] min = {x * 8 + x0, y * 8 + y0, z * 8 + z0}, max = {x * 8 + x1, y * 8 + y1, z * 8 + z1};
        for (int face = 0; face < 6; face++) {
            if (face == 2) continue;
            int a = face >> 1, ua = (a + 1) % 3, va = (a + 2) % 3;
            int[][] c = {{min[ua], min[va]}, {max[ua], min[va]}, {max[ua], max[va]}, {min[ua], max[va]}};
            int[] p = new int[3];
            if (size + 32 > out.length) out = Arrays.copyOf(out, out.length * 2);
            for (int k = 0; k < 4; k++) {
                int n = (face & 1) == 1 ? k : (4 - k) & 3;
                p[a] = (face & 1) == 1 ? max[a] : min[a];
                p[ua] = c[n][0];
                p[va] = c[n][1];
                vertex(p, a, bright ? 255 : FACE_LIGHT[face], layer, bright ? cellLight | 15 : cellLight);
            }
        }
    }

    /** İki çapraz düzlem, her biri iki yönlü. */
    private void cross(int x, int y, int z, int block) {
        for (int k = 0; k < 4; k++) {
            int x0 = x * 8 + 1, x1 = x * 8 + 7, z0 = z * 8 + (k < 2 ? 1 : 7), z1 = z * 8 + (k < 2 ? 7 : 1);
            int[][] c = {{x0, y * 8, z0}, {x1, y * 8, z1}, {x1, y * 8 + 8, z1}, {x0, y * 8 + 8, z0}};
            if (size + 32 > out.length) out = Arrays.copyOf(out, out.length * 2);
            for (int i = 0; i < 4; i++)
                vertex(c[(k & 1) == 0 ? i : (4 - i) & 3], 0, 235, block,
                        block == Blocks.TEX_FLAME ? cellLight | 15 : cellLight);
        }
    }

    private void vertex(int[] p, int a, int light, int layer, int lit) {
        out[size++] = (byte) p[0];
        out[size++] = (byte) p[1];
        out[size++] = (byte) p[2];
        out[size++] = (byte) light;
        out[size++] = (byte) (a == 0 ? p[2] : p[0]);
        out[size++] = (byte) (a == 1 ? p[2] : 128 - p[1]);
        out[size++] = (byte) layer;
        out[size++] = (byte) lit;
    }

    /** Köşeye komşu dört hücrenin açık olanlarının ortalama güneş ve blok ışığı. */
    private int corner(byte[] v, int n, int du, int dv) {
        int l = glow[n] & 255, sky = l >> 4, block = l & 15, count = 1;
        boolean a = !Blocks.solid(v[n + du]), b = !Blocks.solid(v[n + dv]);
        if (a) { l = glow[n + du] & 255; sky += l >> 4; block += l & 15; count++; }
        if (b) { l = glow[n + dv] & 255; sky += l >> 4; block += l & 15; count++; }
        if ((a || b) && !Blocks.solid(v[n + du + dv])) {
            l = glow[n + du + dv] & 255; sky += l >> 4; block += l & 15; count++;
        }
        return (sky + count / 2) / count << 4 | (block + count / 2) / count;
    }

    private static int ao(byte[] v, int n, int du, int dv) {
        int s1 = Blocks.solid(v[n + du]) ? 1 : 0;
        int s2 = Blocks.solid(v[n + dv]) ? 1 : 0;
        if (s1 + s2 == 2) return 0;
        return 3 - s1 - s2 - (Blocks.solid(v[n + du + dv]) ? 1 : 0);
    }

    private void quad(int face, int a, int ua, int va, int plane, int i, int j, int w, int h,
                      int block, int ao, int lit) {
        if (size + 32 > out.length) out = Arrays.copyOf(out, out.length * 2);
        int[][] c = {{i, j}, {i + w, j}, {i + w, j + h}, {i, j + h}};
        int[] aos = {ao & 3, ao >> 2 & 3, ao >> 4 & 3, ao >> 6 & 3};
        boolean positive = (face & 1) == 1;
        // Gölge farkına göre köşegen çevrilir, böylece AO her yönde aynı görünür.
        int shift = aos[0] + aos[2] < aos[1] + aos[3] ? 1 : 0;
        int[] p = new int[3];
        for (int k = 0; k < 4; k++) {
            int n = (k + shift) & 3;
            if (!positive) n = (4 - n) & 3;
            p[a] = plane * 8;
            p[ua] = c[n][0] * 8;
            p[va] = c[n][1] * 8;
            vertex(p, a, FACE_LIGHT[face] * AO_LIGHT[aos[n]] / 255, Blocks.texture(block, face), lit >>> n * 8 & 255);
        }
    }
}
