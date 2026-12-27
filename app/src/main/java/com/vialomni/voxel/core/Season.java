package com.vialomni.voxel.core;

/** Mevsimler. Takvim günü 0, ilk ilkbaharın başıdır. */
public final class Season {
    public static final int DAYS = 9;
    public static final int SPRING = 0, SUMMER = 1, AUTUMN = 2, WINTER = 3;
    public static final String[] NAMES = {"İlkbahar", "Yaz", "Sonbahar", "Kış"};
    /** Renk (r,g,b) ve dokuya karışma oranı. */
    private static final float[][] GRASS = {
            {0.40f, 0.66f, 0.22f, 0f}, {0.42f, 0.60f, 0.16f, 0.45f},
            {0.68f, 0.56f, 0.22f, 0.75f}, {0.88f, 0.91f, 0.96f, 0.92f}};
    private static final float[][] LEAF = {
            {0.24f, 0.50f, 0.18f, 0f}, {0.14f, 0.40f, 0.10f, 0.35f},
            {0.82f, 0.40f, 0.07f, 0.85f}, {0.58f, 0.54f, 0.48f, 0.75f}};

    private Season() {}

    public static int of(double day) { return (int) Math.floorMod((long) Math.floor(day / DAYS), 4L); }

    /** Mevsim içindeki gün, 1'den başlar. */
    public static int dayOf(double day) { return (int) Math.floorMod((long) Math.floor(day), (long) DAYS) + 1; }

    /** Mevsimin son iki gününde renkler sonrakine yumuşakça geçer. */
    public static void tint(double day, float[] grass, float[] leaf) {
        int now = of(day), next = (now + 1) % 4;
        double into = day - Math.floor(day / DAYS) * DAYS;
        float t = (float) Math.max(0, (into - (DAYS - 2)) / 2);
        for (int i = 0; i < 4; i++) {
            grass[i] = GRASS[now][i] + (GRASS[next][i] - GRASS[now][i]) * t;
            leaf[i] = LEAF[now][i] + (LEAF[next][i] - LEAF[now][i]) * t;
        }
    }
}
