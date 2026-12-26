package com.vialomni.voxel.core;

import java.util.Arrays;

/**
 * Greedy meshing + köşe gölgelendirmesi (AO).
 * Girdi 18x18x18: chunk ve çevresinden birer blok. Çıktı köşe başına 8 bayt:
 * x, y, z, ışık, u, v, doku katmanı, 0.
 */
public final class Mesher {
    public static final int P = 18;
    private static final int[] STRIDE = {1, P * P, P};
    private static final int[] FACE_LIGHT = {170, 170, 120, 255, 210, 210};
    private static final int[] AO_LIGHT = {140, 180, 215, 255};

    private byte[] out = new byte[4096];
    private int size;
    private final int[] mask = new int[256];

    public static int index(int x, int y, int z) {
        return (x + 1) + (z + 1) * P + (y + 1) * P * P;
    }

    public byte[] build(byte[] v) {
        size = 0;
        for (int face = 0; face < 6; face++) {
            int a = face >> 1, s = (face & 1) == 0 ? -1 : 1;
            int ua = (a + 1) % 3, va = (a + 2) % 3;
            for (int d = 0; d < 16; d++) {
                for (int j = 0; j < 16; j++)
                    for (int i = 0; i < 16; i++) {
                        int at = index(0, 0, 0) + d * STRIDE[a] + i * STRIDE[ua] + j * STRIDE[va];
                        int block = v[at], n = at + s * STRIDE[a];
                        int key = 0;
                        // Su altındaki zemin de görünsün diye suya bakan katı yüzler de çizilir.
                        if (block != Blocks.AIR && !Blocks.loose(block) && !Blocks.solid(v[n])
                                && !(block == Blocks.WATER && v[n] == Blocks.WATER)) {
                            int u = STRIDE[ua], w = STRIDE[va];
                            int ao = ao(v, n, -u, -w) | ao(v, n, u, -w) << 2
                                    | ao(v, n, u, w) << 4 | ao(v, n, -u, w) << 6;
                            key = block | ao << 8;
                        }
                        mask[i + j * 16] = key;
                    }
                for (int j = 0; j < 16; j++)
                    for (int i = 0; i < 16; ) {
                        int key = mask[i + j * 16];
                        if (key == 0) { i++; continue; }
                        int w = 1, h = 1;
                        int ao = key >> 8;
                        // Yalnızca gölgesi düz olan yüzler birleştirilir.
                        if (ao == (ao & 3) * 0x55) {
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
                        quad(face, a, ua, va, d + (s > 0 ? 1 : 0), i, j, w, h, key & 255, ao);
                        i += w;
                    }
            }
        }
        for (int y = 0; y < 16; y++)
            for (int z = 0; z < 16; z++)
                for (int x = 0; x < 16; x++) {
                    int block = v[index(x, y, z)];
                    if (block == Blocks.TALL_GRASS || Blocks.bush(block)) cross(x, y, z, block);
                    else if (Blocks.loose(block)) pebble(x, y, z, block);
                }
        return Arrays.copyOf(out, size);
    }

    /** Alt yüzü olmayan küçük, yassı kutu. Koordinatlar 1/8 blok. */
    private void pebble(int x, int y, int z, int block) {
        int[] min = {x * 8 + 2, y * 8, z * 8 + 2}, max = {x * 8 + 6, y * 8 + (block == Blocks.LOOSE_STONE ? 2 : 1), z * 8 + 6};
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
                vertex(p, a, FACE_LIGHT[face], Blocks.texture(block, face));
            }
        }
    }

    /** İki çapraz düzlem, her biri iki yönlü. */
    private void cross(int x, int y, int z, int block) {
        for (int k = 0; k < 4; k++) {
            int x0 = x * 8 + 1, x1 = x * 8 + 7, z0 = z * 8 + (k < 2 ? 1 : 7), z1 = z * 8 + (k < 2 ? 7 : 1);
            int[][] c = {{x0, y * 8, z0}, {x1, y * 8, z1}, {x1, y * 8 + 8, z1}, {x0, y * 8 + 8, z0}};
            if (size + 32 > out.length) out = Arrays.copyOf(out, out.length * 2);
            for (int i = 0; i < 4; i++) vertex(c[(k & 1) == 0 ? i : (4 - i) & 3], 0, 235, block);
        }
    }

    private void vertex(int[] p, int a, int light, int layer) {
        out[size++] = (byte) p[0];
        out[size++] = (byte) p[1];
        out[size++] = (byte) p[2];
        out[size++] = (byte) light;
        out[size++] = (byte) (a == 0 ? p[2] : p[0]);
        out[size++] = (byte) (a == 1 ? p[2] : 128 - p[1]);
        out[size++] = (byte) layer;
        out[size++] = 0;
    }

    private static int ao(byte[] v, int n, int du, int dv) {
        int s1 = Blocks.solid(v[n + du]) ? 1 : 0;
        int s2 = Blocks.solid(v[n + dv]) ? 1 : 0;
        if (s1 + s2 == 2) return 0;
        return 3 - s1 - s2 - (Blocks.solid(v[n + du + dv]) ? 1 : 0);
    }

    private void quad(int face, int a, int ua, int va, int plane, int i, int j, int w, int h,
                      int block, int ao) {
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
            vertex(p, a, FACE_LIGHT[face] * AO_LIGHT[aos[n]] / 255, Blocks.texture(block, face));
        }
    }
}
