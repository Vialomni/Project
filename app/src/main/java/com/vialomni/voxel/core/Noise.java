package com.vialomni.voxel.core;

import java.util.Random;

/** Klasik Perlin gürültüsü. Oluşturulduktan sonra değişmez, iş parçacıkları paylaşabilir. */
public final class Noise {
    private final int[] p = new int[512];

    public Noise(long seed) {
        Random r = new Random(seed);
        for (int i = 0; i < 256; i++) p[i] = i;
        for (int i = 255; i > 0; i--) {
            int j = r.nextInt(i + 1), t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        System.arraycopy(p, 0, p, 256, 256);
    }

    private static float fade(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static int floor(float v) { int i = (int) v; return v < i ? i - 1 : i; }

    private static float grad(int h, float x, float y, float z) {
        h &= 15;
        float u = h < 8 ? x : y;
        float v = h < 4 ? y : h == 12 || h == 14 ? x : z;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    public float get(float x, float y, float z) {
        int xi = floor(x), yi = floor(y), zi = floor(z);
        x -= xi; y -= yi; z -= zi;
        int X = xi & 255, Y = yi & 255, Z = zi & 255;
        int A = p[X] + Y, B = p[X + 1] + Y;
        int AA = p[A] + Z, AB = p[A + 1] + Z, BA = p[B] + Z, BB = p[B + 1] + Z;
        float u = fade(x), v = fade(y), w = fade(z);
        return lerp(
                lerp(lerp(grad(p[AA], x, y, z), grad(p[BA], x - 1, y, z), u),
                        lerp(grad(p[AB], x, y - 1, z), grad(p[BB], x - 1, y - 1, z), u), v),
                lerp(lerp(grad(p[AA + 1], x, y, z - 1), grad(p[BA + 1], x - 1, y, z - 1), u),
                        lerp(grad(p[AB + 1], x, y - 1, z - 1), grad(p[BB + 1], x - 1, y - 1, z - 1), u), v), w);
    }

    public float fbm(float x, float z, int octaves) {
        float sum = 0, amp = 1;
        for (int i = 0; i < octaves; i++) {
            sum += get(x, 0.37f + i * 7.1f, z) * amp;
            x *= 2; z *= 2; amp *= 0.5f;
        }
        return sum;
    }
}
