package com.vialomni.voxel.core;

import java.util.Random;

/** Tüm dokular kodla üretilir (16x16, ARGB). Hazır görsel kullanılmaz. */
public final class Textures {
    private Textures() {}

    public static int[] make(int layer) {
        int[] p = new int[256];
        Random r = new Random(layer * 7919L);
        switch (layer) {
            case Blocks.GRASS: noise(p, r, 0x5E9C3A, 18); speck(p, r, 0x7FBF4F, 30); break;
            case Blocks.DIRT: noise(p, r, 0x7A5436, 14); speck(p, r, 0x5A3B24, 25); break;
            case Blocks.STONE: noise(p, r, 0x808085, 10); cracks(p, r, 0x5E5E64, 9); break;
            case Blocks.GRANITE: noise(p, r, 0x9A7468, 12); speck(p, r, 0x3E3434, 30); speck(p, r, 0xD8C0B8, 25); break;
            case Blocks.BASALT: noise(p, r, 0x3C3D44, 8); cracks(p, r, 0x26272C, 8); break;
            case Blocks.LIMESTONE: noise(p, r, 0xB9B29A, 8); bands(p, 0xA59D85); break;
            case Blocks.FLINT_LIMESTONE: noise(p, r, 0xB9B29A, 8); bands(p, 0xA59D85); nodules(p, r, 4); break;
            case Blocks.SAND: noise(p, r, 0xD9C98E, 9); speck(p, r, 0xBFAE72, 20); break;
            case Blocks.GRAVEL: pebbles(p, r); break;
            case Blocks.FLINT_GRAVEL: pebbles(p, r); nodules(p, r, 3); break;
            case Blocks.CLAY: noise(p, r, 0x8E8FA6, 6); bands(p, 0x7F8098); break;
            case Blocks.WATER: noise(p, r, 0x2F6FC4, 6); speck(p, r, 0x5A95E0, 14); break;
            case Blocks.LOG:
                noise(p, r, 0x6B4A2B, 8);
                for (int i = 0; i < 256; i++) if ((i % 16) % 4 == 1) p[i] = shade(p[i], -28);
                break;
            case Blocks.LEAVES: noise(p, r, 0x3C7A2E, 24); speck(p, r, 0x1F4A18, 50); break;
            case Blocks.SNOW: noise(p, r, 0xEEF3FA, 5); break;
            case Blocks.LOOSE_FLINT: noise(p, r, 0x33343C, 8); speck(p, r, 0x6A6C78, 24); break;
            case Blocks.TEX_GRASS_SIDE:
                noise(p, r, 0x7A5436, 14);
                for (int x = 0; x < 16; x++) {
                    int depth = 2 + r.nextInt(4);
                    for (int y = 0; y < depth; y++) p[x + y * 16] = color(0x5E9C3A, r.nextInt(31) - 15);
                }
                break;
            case Blocks.TEX_LOG_TOP:
                for (int y = 0; y < 16; y++)
                    for (int x = 0; x < 16; x++) {
                        int ring = (int) Math.max(Math.abs(x - 7.5f), Math.abs(y - 7.5f));
                        int base = ring == 7 ? 0x6B4A2B : ring % 2 == 0 ? 0xB89160 : 0x9C774B;
                        p[x + y * 16] = color(base, r.nextInt(11) - 5);
                    }
                break;
            default: noise(p, r, 0xFF00FF, 0);
        }
        return p;
    }

    /** Envanter simgesi; blok olmayan yerler saydamdır. */
    public static int[] icon(int item) {
        if (item < Blocks.COUNT) {
            int[] p = make(Blocks.texture(item, 0));
            if (Blocks.loose(item))
                for (int i = 0; i < 256; i++) {
                    int dx = i % 16 - 8, dy = i / 16 - 9;
                    if (dx * dx + dy * dy * 2 > 36) p[i] = 0;
                }
            return p;
        }
        int[] p = new int[256];
        for (int i = 2; i < (item == Items.STICK ? 14 : 11); i++) {
            p[i + (15 - i) * 16] = color(0x8A5F35, 0);
            p[i + 1 + (15 - i) * 16] = color(0x6B4A2B, 0);
        }
        if (Items.isTool(item)) {
            int rgb = Items.material(item) == Items.FLINT ? 0x454754 : 0xA9A9AE;
            String[] shape = Items.SHAPES[Items.kind(item)];
            for (int y = 0; y < 8; y++)
                for (int x = 0; x < 8; x++)
                    if (shape[y].charAt(x) == '#') p[x + 7 + (y + 1) * 16] = color(rgb, y < 3 ? 20 : -10);
        }
        return p;
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private static int color(int rgb, int d) {
        return 0xFF000000 | clamp((rgb >> 16 & 255) + d) << 16
                | clamp((rgb >> 8 & 255) + d) << 8 | clamp((rgb & 255) + d);
    }

    private static int shade(int argb, int d) { return color(argb & 0xFFFFFF, d); }

    private static void noise(int[] p, Random r, int rgb, int amount) {
        for (int i = 0; i < 256; i++) p[i] = color(rgb, r.nextInt(amount * 2 + 1) - amount);
    }

    private static void speck(int[] p, Random r, int rgb, int count) {
        for (int i = 0; i < count; i++) p[r.nextInt(256)] = color(rgb, r.nextInt(11) - 5);
    }

    private static void cracks(int[] p, Random r, int rgb, int count) {
        for (int i = 0; i < count; i++) {
            int x = r.nextInt(16), y = r.nextInt(16), len = 2 + r.nextInt(4);
            for (int k = 0; k < len; k++) {
                p[(x + k) % 16 + y * 16] = color(rgb, 0);
                if (r.nextInt(3) == 0) y = (y + 1) % 16;
            }
        }
    }

    private static void bands(int[] p, int rgb) {
        for (int x = 0; x < 16; x++) {
            p[x + (4 + (x / 6) % 2) * 16] = color(rgb, 0);
            p[x + (11 + (x / 5) % 2) * 16] = color(rgb, 0);
        }
    }

    private static void blob(int[] p, int cx, int cy, int w, int h, int rgb) {
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if ((x == 0 || x == w - 1) && (y == 0 || y == h - 1)) continue;
                int d = y == 0 ? 25 : y == h - 1 ? -25 : 0;
                p[(cx + x) % 16 + (cy + y) % 16 * 16] = color(rgb, d);
            }
    }

    private static void pebbles(int[] p, Random r) {
        noise(p, r, 0x66615C, 12);
        int[] tones = {0x8C8780, 0x9D948A, 0x77736F, 0x8F8072};
        for (int i = 0; i < 22; i++)
            blob(p, r.nextInt(16), r.nextInt(16), 3 + r.nextInt(2), 3, tones[r.nextInt(4)]);
    }

    /** Çakmaktaşı: koyu, keskin parçalar. */
    private static void nodules(int[] p, Random r, int count) {
        for (int i = 0; i < count; i++)
            blob(p, r.nextInt(16), r.nextInt(16), 4, 3 + r.nextInt(2), 0x33343C);
    }
}
