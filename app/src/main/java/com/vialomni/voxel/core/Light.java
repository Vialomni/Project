package com.vialomni.voxel.core;

import java.util.Arrays;

/**
 * Güneş ve blok ışığı. İkisi de boş hücrelerde yayılır, her adımda 1 azalır.
 * Güneş kaynağı, kendi sütunundaki en üst katı bloktan yukarıda kalan hücrelerdir.
 */
public final class Light {
    private static final int M = 15;
    /** Hesap hacminin kenarı: chunk ve her yönde 15 blok. */
    public static final int S = 16 + 2 * M;
    private static final int V = S * S * S;
    private static final int[] STEP = {1, -1, S, -S, S * S, -S * S};

    private static final class Scratch {
        final byte[] blocks = new byte[V], sky = new byte[V], glow = new byte[V];
        final int[] queue = new int[V];
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    private Light() {}

    public static boolean emits(byte[] blocks) {
        for (byte b : blocks) if (Blocks.light(b) > 0) return true;
        return false;
    }

    /**
     * near: chunk ve 26 komşusu (x + z*3 + y*9), her biri 4096 blok.
     * tops: S*S sütun için en üst katı bloğun dünya yüksekliği. baseY: chunk'ın alt kenarı.
     * Sonuç Mesher düzeninde 18x18x18, her bayt güneş&lt;&lt;4 | blok; her yer açık gökse null.
     */
    public static byte[] compute(byte[][] near, int[] tops, int baseY, boolean emitters) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int t : tops) {
            low = Math.min(low, t);
            high = Math.max(high, t);
        }
        if (!emitters) {
            if (high < baseY - 1) return null;                               // tamamen açık gök
            if (low >= baseY + 16 + M) return new byte[Mesher.P * Mesher.P * Mesher.P];  // tamamen yer altı
        }
        Scratch s = SCRATCH.get();
        byte[] blocks = s.blocks, sky = s.sky, glow = s.glow;
        for (int y = 0; y < S; y++)
            for (int z = 0; z < S; z++) {
                int wy = y - M + 16, wz = z - M + 16;
                int from = (wz & 15) << 4 | (wy & 15) << 8;
                int row = (wz >> 4) * 3 + (wy >> 4) * 9;
                int to = z * S + y * S * S;
                // x boyunca üç chunk'tan kesintisiz kopya.
                System.arraycopy(near[row], from + 16 - M, blocks, to, M);
                System.arraycopy(near[row + 1], from, blocks, to + M, 16);
                System.arraycopy(near[row + 2], from, blocks, to + M + 16, M);
            }
        for (int y = 0; y < S; y++) {
            int wy = baseY - M + y;
            for (int i = 0; i < S * S; i++) {
                int at = i + y * S * S;
                sky[at] = (byte) (wy > tops[i] && !Blocks.solid(blocks[at]) ? 15 : 0);
            }
        }
        // Yalnızca gölgeye komşu aydınlık hücreler kuyruğa girer.
        int tail = 0;
        for (int at = 0; at < V; at++) {
            if (sky[at] != 15) continue;
            int x = at % S, z = at / S % S, y = at / S / S;
            if (x < S - 1 && dark(blocks, sky, at + 1) || x > 0 && dark(blocks, sky, at - 1)
                    || z < S - 1 && dark(blocks, sky, at + S) || z > 0 && dark(blocks, sky, at - S)
                    || y > 0 && dark(blocks, sky, at - S * S))
                s.queue[tail++] = at;
        }
        for (int head = 0; head < tail; head++) {
            int at = s.queue[head], level = sky[at] - 1;
            if (level <= 0) continue;
            int x = at % S, z = at / S % S, y = at / S / S;
            for (int f = 0; f < 6; f++) {
                int p = f < 2 ? x : f < 4 ? z : y;
                if ((f & 1) == 0 ? p == S - 1 : p == 0) continue;
                int n = at + STEP[f];
                if (sky[n] >= level || Blocks.solid(blocks[n])) continue;
                sky[n] = (byte) level;
                s.queue[tail++] = n;
            }
        }
        if (emitters) spreadBlockLight(blocks, glow);
        byte[] out = new byte[Mesher.P * Mesher.P * Mesher.P];
        for (int y = -1; y <= 16; y++)
            for (int z = -1; z <= 16; z++)
                for (int x = -1; x <= 16; x++) {
                    int at = x + M + (z + M) * S + (y + M) * S * S;
                    out[Mesher.index(x, y, z)] = (byte) (sky[at] << 4 | (emitters ? glow[at] : 0));
                }
        return out;
    }

    private static boolean dark(byte[] blocks, byte[] sky, int at) {
        return sky[at] == 0 && !Blocks.solid(blocks[at]);
    }

    private static void spreadBlockLight(byte[] blocks, byte[] level) {
        Arrays.fill(level, (byte) 0);
        int[][] queue = new int[16][64];
        int[] size = new int[16];
        for (int i = 0; i < V; i++) {
            int l = Blocks.light(blocks[i]);
            if (l > 0) {
                level[i] = (byte) l;
                queue[l] = push(queue[l], size[l]++, i);
            }
        }
        for (int l = 15; l > 1; l--)
            for (int k = 0; k < size[l]; k++) {
                int at = queue[l][k];
                int x = at % S, z = at / S % S, y = at / S / S;
                for (int f = 0; f < 6; f++) {
                    int p = f < 2 ? x : f < 4 ? z : y;
                    if ((f & 1) == 0 ? p == S - 1 : p == 0) continue;
                    int n = at + STEP[f];
                    if (level[n] >= l - 1 || Blocks.solid(blocks[n])) continue;
                    level[n] = (byte) (l - 1);
                    queue[l - 1] = push(queue[l - 1], size[l - 1]++, n);
                }
            }
    }

    private static int[] push(int[] a, int at, int v) {
        if (at == a.length) a = Arrays.copyOf(a, at * 2);
        a[at] = v;
        return a;
    }
}
