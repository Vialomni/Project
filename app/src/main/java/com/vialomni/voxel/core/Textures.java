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
            case Blocks.TALL_GRASS:
                // Saydam zemin; rengi yeşil ki uzakta kararmasın.
                java.util.Arrays.fill(p, 0x005E9C3A);
                for (int x = 1; x < 15; x++) {
                    int top = 2 + r.nextInt(9), lean = r.nextInt(3) - 1;
                    for (int y = 15; y >= top; y--) {
                        int bx = Math.max(0, Math.min(15, x + (y < 8 ? lean : 0)));
                        p[bx + y * 16] = color(0x6FB044, r.nextInt(31) - 15 + (15 - y) * 2);
                    }
                }
                break;
            case Blocks.BERRY_BUSH:
            case Blocks.BUSH:
                java.util.Arrays.fill(p, 0x002F6B28);
                for (int y = 3; y < 16; y++)
                    for (int x = 0; x < 16; x++) {
                        double dx = (x - 7.5) / 8, dy = (y - 10.0) / 7;
                        if (dx * dx + dy * dy < 1 && r.nextInt(8) > 0) p[x + y * 16] = color(0x3F7F32, r.nextInt(41) - 20);
                    }
                if (layer == Blocks.BERRY_BUSH) {
                    int[][] at = {{3, 8}, {10, 6}, {6, 11}, {12, 11}, {8, 8}, {4, 13}};
                    for (int[] b : at)
                        for (int k = 0; k < 4; k++)
                            p[b[0] + k % 2 + (b[1] + k / 2) * 16] = color(0xC8283C, k == 0 ? 50 : 0);
                }
                break;
            case Blocks.CAMPFIRE:
            case Blocks.CAMPFIRE_LIT:      // yalnızca envanter simgesi
                for (int i = 0; i < 12; i++) {
                    p[2 + i + (10 + i / 3) * 16] = p[2 + i + (11 + i / 3) * 16] = color(0x6B4A2B, 0);
                    p[13 - i + (10 + i / 3) * 16] = p[13 - i + (11 + i / 3) * 16] = color(0x8A5F35, 0);
                }
                for (int x = 4; x < 12; x++)
                    for (int y = 6 + r.nextInt(4); y < 11; y++) p[x + y * 16] = color(0xC9AE5C, r.nextInt(41) - 20);
                break;
            case Blocks.TORCH:             // yalnızca envanter simgesi
                for (int y = 7; y < 16; y++) p[7 + y * 16] = p[8 + y * 16] = color(0x8A5F35, y % 3 * -12);
                for (int y = 1; y < 7; y++)
                    for (int x = 5; x < 11; x++)
                        if (Math.abs(x - 7.5) + Math.abs(y - 4) < 4) p[x + y * 16] = color(y > 3 ? 0xF07818 : 0xFFD040, 0);
                break;
            case Blocks.RAW_POT:
            case Blocks.POT:
                noise(p, r, layer == Blocks.POT ? 0xA4542F : 0x8E8FA6, 8);
                for (int x = 0; x < 16; x++) p[x + 5 * 16] = p[x + 6 * 16] = color(layer == Blocks.POT ? 0x6E3520 : 0x6E6F86, 0);
                break;
            case Blocks.KILN:
            case Blocks.KILN_LIT:
                noise(p, r, 0x6B4A2B, 10);
                for (int i = 0; i < 90; i++) p[r.nextInt(128)] = color(0xC9AE5C, r.nextInt(31) - 15);
                break;
            case Blocks.TEX_FLAME:
                for (int x = 0; x < 16; x++) {
                    int top = 1 + r.nextInt(6) + (int) Math.abs(x - 7.5);
                    for (int y = top; y < 16; y++) p[x + y * 16] = color(y > 11 ? 0xFFE060 : y > 6 ? 0xFF9820 : 0xE04810, r.nextInt(21) - 10);
                }
                break;
            case Blocks.CHEST:
            case Blocks.TEX_CHEST_TOP:
                for (int y = 0; y < 16; y++)
                    for (int x = 0; x < 16; x++) {
                        boolean rim = x == 0 || x == 15 || y == 0 || y == 15
                                || layer == Blocks.CHEST && y == 4;
                        int weave = ((x / 3 + y / 2) % 2 == 0) ? 0xC2A45A : 0xA3873F;
                        p[x + y * 16] = color(rim ? 0x6B4A2B : weave, r.nextInt(13) - 6);
                    }
                break;
            case Blocks.FARMLAND:
                noise(p, r, 0x5C3D26, 10);
                for (int i = 0; i < 256; i++) if (i % 16 % 4 >= 2) p[i] = shade(p[i], -24);
                break;
            case Blocks.WHEAT: case Blocks.WHEAT + 1: case Blocks.WHEAT + 2: case Blocks.WHEAT + 3: {
                int stage = layer - Blocks.WHEAT;
                java.util.Arrays.fill(p, 0x006F9A3A);
                int height = new int[]{4, 8, 12, 14}[stage];
                for (int x = 1; x < 15; x += 2) {
                    int top = 16 - height + r.nextInt(3);
                    for (int y = top; y < 16; y++)
                        p[x + y * 16] = color(stage == 3 ? 0xC9A444 : 0x6FA83C, r.nextInt(25) - 12);
                    if (stage >= 2)
                        for (int y = top; y < top + 4; y++)
                            p[x + 1 + y * 16] = color(stage == 3 ? 0xE8C25A : 0x9CBC52, y % 2 * -20);
                }
                break;
            }
            case Blocks.CARROTS: case Blocks.CARROTS + 1: case Blocks.CARROTS + 2: case Blocks.CARROTS + 3: {
                int stage = layer - Blocks.CARROTS;
                java.util.Arrays.fill(p, 0x003F8A30);
                int height = new int[]{3, 6, 9, 10}[stage];
                for (int x = 1; x < 15; x += 3)
                    for (int y = 16 - height + r.nextInt(2); y < 16; y++)
                        for (int k = 0; k < 2; k++)
                            p[x + k + y * 16] = color(0x4C9A38, r.nextInt(33) - 16);
                if (stage == 3)
                    for (int x = 1; x < 15; x += 3)
                        for (int y = 12; y < 16; y++) p[x + y * 16] = p[x + 1 + y * 16] = color(0xE87A1C, (15 - y) * 8);
                break;
            }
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
        if (item == Blocks.RAW_POT || item == Blocks.POT) {
            int[] tex = make(item), p = new int[256];
            for (int y = 2; y < 15; y++) {
                int half = y < 4 ? 4 : y < 6 ? 3 : y < 12 ? 6 : y < 14 ? 5 : 4;
                for (int x = 8 - half; x < 8 + half; x++) p[x + y * 16] = tex[x + y * 16];
            }
            return p;
        }
        if (item < Blocks.COUNT) {
            int[] p = make(Blocks.texture(item, 0));
            if (item == Blocks.LOOSE_STONE || item == Blocks.LOOSE_FLINT)
                for (int i = 0; i < 256; i++) {
                    int dx = i % 16 - 8, dy = i / 16 - 9;
                    if (dx * dx + dy * dy * 2 > 36) p[i] = 0;
                }
            return p;
        }
        int[] p = new int[256];
        if (item == Items.WHEAT_SEEDS || item == Items.CARROT_SEEDS || item == Items.GRAIN) {
            int rgb = item == Items.WHEAT_SEEDS ? 0xD8B458 : item == Items.CARROT_SEEDS ? 0x8A6A45 : 0xF0CC60;
            int[][] at = {{3, 4}, {9, 3}, {6, 8}, {11, 9}, {3, 11}, {8, 12}};
            for (int[] b : at)
                for (int k = 0; k < (item == Items.GRAIN ? 6 : 4); k++)
                    p[b[0] + k % 2 + (b[1] + k / 2) * 16] = color(rgb, k == 0 ? 40 : -k * 6);
        } else if (item == Items.CARROT) {
            for (int y = 5; y < 15; y++) {
                int half = Math.max(1, (15 - y) / 3 + 1);
                for (int x = 8 - half; x < 8 + half; x++) p[x + y * 16] = color(0xE87A1C, x < 8 ? 20 : -20);
            }
            for (int y = 1; y < 5; y++) p[5 + y + y * 16] = p[8 + y * 16] = p[11 - y + y * 16] = color(0x3F8A30, 0);
        } else if (item == Items.DOUGH || item == Items.BREAD) {
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++) {
                    double dx = (x - 7.5) / 7, dy = (y - 9.0) / 5, d = dx * dx + dy * dy;
                    if (d >= 1) continue;
                    boolean bread = item == Items.BREAD;
                    int cut = bread && y < 9 && (x + y) % 5 == 0 ? 45 : 0;
                    p[x + y * 16] = color(bread ? 0xB0702C : 0xE8D4A8, d > 0.65 ? -30 : cut);
                }
        } else if (item == Items.RAW_MEAT || item == Items.COOKED_MEAT) {
            boolean cooked = item == Items.COOKED_MEAT;
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++) {
                    double dx = (x - 7.5) / 6.5, dy = (y - 8.0) / 4.5, d = dx * dx + dy * dy;
                    if (d < 1) p[x + y * 16] = color(cooked ? 0x8A4A24 : 0xD85060, d > 0.6 ? -30 : (x + y) % 5 == 0 ? 40 : 0);
                }
        } else if (item == Items.DRY_GRASS) {
            for (int k = 0; k < 6; k++)
                for (int i = 2; i < 14; i++)
                    p[2 + k * 2 + (i < 7 ? (k - 3) / 2 : 0) + i * 16] = color(0xC9AE5C, k * 8 - 20);
            for (int x = 3; x < 13; x++) p[x + 9 * 16] = color(0x8A6A3A, 0);
        } else if (item == Items.FIRE_STARTER) {
            for (int x = 1; x < 15; x++) p[x + 12 * 16] = p[x + 13 * 16] = color(0x8A5F35, x % 4 * -8);
            for (int y = 1; y < 12; y++) p[8 + y * 16] = p[9 + y * 16] = color(0x6B4A2B, y % 3 * 10);
            p[7 + 11 * 16] = p[10 + 11 * 16] = color(0xF07818, 0);
        } else if (item == Items.BERRY) {
            int[][] at = {{5, 8}, {11, 8}, {8, 12}};
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++)
                    for (int[] b : at)
                        if (Math.hypot(x - b[0], y - b[1]) < 3.2)
                            p[x + y * 16] = color(0xC8283C, x < b[0] && y < b[1] ? 60 : 0);
            for (int y = 2; y < 7; y++) p[8 + y * 16] = color(0x3F7F32, 0);
        } else if (item == Items.FIBER) {
            for (int k = 0; k < 4; k++)
                for (int i = 2; i < 14; i++) p[Math.min(15, i + k - 1) + (15 - i + k / 2) * 16] = color(0x8FBF4A, k * 12 - 20);
        } else if (item == Items.ROPE) {
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++) {
                    double d = Math.hypot(x - 7.5, y - 7.5);
                    if (d > 3 && d < 7) p[x + y * 16] = color(0xC2A45A, (x + y) % 3 == 0 ? -40 : 0);
                }
        } else if (item == Items.BASKET) {
            for (int y = 3; y < 15; y++)
                for (int x = 2; x < 14; x++)
                    if (y >= 7 || x == 3 || x == 12 || y == 3 && x > 2 && x < 13)
                        p[x + y * 16] = color(((x / 2 + y / 2) % 2 == 0) ? 0xC2A45A : 0x8A6A3A, 0);
        } else if (Items.isHead(item)) {
            shape(p, Items.headKind(item), Items.material(item), 4, 4);
        } else {
            for (int i = 2; i < (item == Items.STICK ? 14 : 11); i++) {
                p[i + (15 - i) * 16] = color(0x8A5F35, 0);
                p[i + 1 + (15 - i) * 16] = color(0x6B4A2B, 0);
            }
            if (Items.isTool(item)) shape(p, Items.kind(item), Items.material(item), 7, 1);
        }
        return p;
    }

    private static void shape(int[] p, int kind, int material, int ox, int oy) {
        int rgb = material == Items.FLINT ? 0x454754 : 0xA9A9AE;
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++)
                if (Items.SHAPES[kind][y].charAt(x) == '#') p[x + ox + (y + oy) * 16] = color(rgb, y < 3 ? 20 : -10);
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
