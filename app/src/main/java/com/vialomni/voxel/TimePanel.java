package com.vialomni.voxel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.vialomni.voxel.core.DayCycle;
import java.util.Locale;

/** GEÇİCİ: gece-gündüzü denemek için zaman paneli. Sonraki sürümde kaldırılacak. */
final class TimePanel {
    private static final int[] SPEEDS = {1, 10, 60, 300};
    private static final int[] HOURS = {6, 12, 18, 0};

    private final Renderer renderer;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF toggle = new RectF(), back = new RectF(), speed = new RectF(), skip = new RectF(), season = new RectF();
    private final RectF[] hours = {new RectF(), new RectF(), new RectF(), new RectF()};
    private boolean open;
    private float u;

    TimePanel(Renderer renderer) { this.renderer = renderer; }

    void layout(int w, int h) {
        u = Math.min(w, h) / 100f;
        toggle.set(4 * u, 16 * u, 30 * u, 25 * u);
        back.set(4 * u, 27 * u, 64 * u, 69 * u);
        season.set(6 * u, 58 * u, 62 * u, 67 * u);
        speed.set(6 * u, 35 * u, 33 * u, 45 * u);
        skip.set(35 * u, 35 * u, 62 * u, 45 * u);
        for (int i = 0; i < 4; i++)
            hours[i].set((6 + i * 14.25f) * u, 47 * u, (19.25f + i * 14.25f) * u, 56 * u);
    }

    void draw(Canvas c) {
        button(c, toggle, open ? "Kapat" : "Zaman");
        if (!open) return;
        paint.setColor(0x88000000);
        c.drawRoundRect(back, 16, 16, paint);
        double time = renderer.save.time();
        int minutes = (int) (DayCycle.hour(time) * 60);
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(4 * u);
        c.drawText(String.format(Locale.ROOT, "Gün %d  Saat %02d:%02d",
                (int) time + 1, minutes / 60, minutes % 60), back.centerX(), 32.5f * u, paint);
        button(c, speed, "Hız: x" + renderer.timeSpeed);
        button(c, skip, "+1 saat");
        button(c, season, "+1 mevsim");
        for (int i = 0; i < 4; i++)
            button(c, hours[i], String.format(Locale.ROOT, "%02d:00", HOURS[i]));
    }

    private void button(Canvas c, RectF r, String text) {
        paint.setColor(0x66000000);
        c.drawRoundRect(r, 16, 16, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(Math.min(r.height() * 0.5f, r.width() * 0.2f));
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, r.centerX(), r.centerY() + paint.getTextSize() * 0.35f, paint);
    }

    /** Dokunuş panele aitse true. */
    boolean tap(float x, float y) {
        if (toggle.contains(x, y)) {
            open = !open;
            return true;
        }
        if (!open || !back.contains(x, y)) return false;
        if (speed.contains(x, y)) {
            int i = 0;
            while (i < SPEEDS.length - 1 && SPEEDS[i] != renderer.timeSpeed) i++;
            renderer.timeSpeed = SPEEDS[(i + 1) % SPEEDS.length];
        } else if (skip.contains(x, y)) renderer.save.advance(1 / 24.0);
        else if (season.contains(x, y)) renderer.save.advance(com.vialomni.voxel.core.Season.DAYS);
        for (int i = 0; i < 4; i++)
            if (hours[i].contains(x, y)) renderer.save.skipTo(HOURS[i]);
        return true;
    }
}
