package com.vialomni.voxel.core;

/** Gece-gündüz. Zaman "oyun günü" cinsindendir; tam kısım gün, kesir saat. */
public final class DayCycle {
    /** Vintage Story varsayılanı: bir oyun günü 48 gerçek dakika. */
    public static final double DAY_SECONDS = 48 * 60;
    public static final double START = 8 / 24.0;

    private static final float[] DAY_SKY = {0.55f, 0.75f, 0.94f}, NIGHT_SKY = {0.02f, 0.03f, 0.08f},
            DUSK_SKY = {0.93f, 0.52f, 0.30f}, NIGHT_LIGHT = {0.20f, 0.23f, 0.34f};

    public static float hour(double time) {
        return (float) ((time - Math.floor(time)) * 24);
    }

    /** Güneşin doğuşa göre açısı: 06:00'da 0, 12:00'de tepede, 18:00'de batıda. */
    public static double angle(double time) {
        return (hour(time) - 6) / 24 * 2 * Math.PI;
    }

    /** İlerideki ilk "hour" saatine götürür; zaman geri gitmez. */
    public static double next(double time, float hour) {
        double t = Math.floor(time) + hour / 24.0;
        return t > time + 1e-6 ? t : t + 1;
    }

    /** Gökyüzü (ve sis) rengi ile dünyaya çarpılan ışık rengi. */
    public static void colors(double time, float[] sky, float[] light) {
        float height = (float) Math.sin(angle(time));
        float day = smooth((height + 0.2f) / 0.45f);
        float dusk = smooth(1 - Math.abs(height) / 0.35f);
        for (int i = 0; i < 3; i++) {
            float base = NIGHT_SKY[i] + (DAY_SKY[i] - NIGHT_SKY[i]) * day;
            sky[i] = base + (DUSK_SKY[i] - base) * dusk * 0.7f;
            light[i] = NIGHT_LIGHT[i] + (1 - NIGHT_LIGHT[i]) * day;
        }
        // Gün doğumu ve batımında ışık hafif turuncuya döner.
        light[1] *= 1 - 0.10f * dusk;
        light[2] *= 1 - 0.22f * dusk;
    }

    private static float smooth(float v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }
}
