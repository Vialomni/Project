package com.vialomni.uzay;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class GameView extends View {
    private static class Thing {
        float x, y, speed;
        Thing(float x, float y, float speed) { this.x = x; this.y = y; this.speed = speed; }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random random = new Random();
    private final ArrayList<Thing> stars = new ArrayList<>();
    private final ArrayList<Thing> bullets = new ArrayList<>();
    private final ArrayList<Thing> enemies = new ArrayList<>();
    private final SharedPreferences prefs;

    private float w, h, unit, shipX, shipY, lastTouchX, lastTouchY;
    private float fireTimer, spawnTimer, safeTimer;
    private int score, best, lives;
    private boolean over, running = true;
    private long lastTime;

    public GameView(Context context) {
        super(context);
        prefs = context.getSharedPreferences("uzay", Context.MODE_PRIVATE);
        best = prefs.getInt("best", 0);
    }

    public void pause() { running = false; }

    public void resume() {
        running = true;
        lastTime = 0;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldW, int oldH) {
        w = width;
        h = height;
        unit = w / 100f;
        stars.clear();
        for (int i = 0; i < 60; i++) {
            stars.add(new Thing(random.nextFloat() * w, random.nextFloat() * h,
                    unit * (5 + random.nextInt(20))));
        }
        reset();
    }

    private void reset() {
        bullets.clear();
        enemies.clear();
        shipX = w / 2;
        shipY = h * 0.82f;
        score = 0;
        lives = 3;
        over = false;
        fireTimer = spawnTimer = safeTimer = 0;
    }

    private void update(float dt) {
        for (Thing s : stars) {
            s.y += s.speed * dt;
            if (s.y > h) { s.y = 0; s.x = random.nextFloat() * w; }
        }
        if (over) return;

        safeTimer -= dt;
        fireTimer -= dt;
        if (fireTimer <= 0) {
            bullets.add(new Thing(shipX, shipY - unit * 6, unit * 130));
            fireTimer = 0.25f;
        }
        spawnTimer -= dt;
        if (spawnTimer <= 0) {
            float speed = unit * (25 + random.nextInt(20) + Math.min(score, 100) * 0.4f);
            enemies.add(new Thing(unit * 6 + random.nextFloat() * (w - unit * 12), -unit * 6, speed));
            spawnTimer = Math.max(0.35f, 1.1f - score * 0.01f);
        }

        for (Iterator<Thing> it = bullets.iterator(); it.hasNext(); ) {
            Thing b = it.next();
            b.y -= b.speed * dt;
            if (b.y < 0) it.remove();
        }

        for (Iterator<Thing> it = enemies.iterator(); it.hasNext(); ) {
            Thing e = it.next();
            e.y += e.speed * dt;
            boolean dead = false;
            for (Iterator<Thing> bt = bullets.iterator(); bt.hasNext(); ) {
                Thing b = bt.next();
                if (near(e, b.x, b.y, unit * 6)) {
                    bt.remove();
                    score++;
                    dead = true;
                    break;
                }
            }
            if (!dead && safeTimer <= 0 && near(e, shipX, shipY, unit * 9)) {
                lives--;
                safeTimer = 1.5f;
                dead = true;
            }
            if (dead || e.y > h + unit * 6) it.remove();
        }

        if (lives <= 0) {
            over = true;
            if (score > best) {
                best = score;
                prefs.edit().putInt("best", best).apply();
            }
        }
    }

    private boolean near(Thing a, float x, float y, float r) {
        float dx = a.x - x, dy = a.y - y;
        return dx * dx + dy * dy < r * r;
    }

    private void triangle(Canvas c, float x, float y, float size, int color) {
        path.reset();
        path.moveTo(x, y - size);
        path.lineTo(x - Math.abs(size), y + size);
        path.lineTo(x + Math.abs(size), y + size);
        path.close();
        paint.setColor(color);
        c.drawPath(path, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastTime == 0 ? 0 : Math.min((now - lastTime) / 1e9f, 0.05f);
        lastTime = now;
        update(dt);

        c.drawColor(Color.rgb(8, 10, 30));
        paint.setColor(Color.GRAY);
        for (Thing s : stars) c.drawCircle(s.x, s.y, unit * 0.3f, paint);
        paint.setColor(Color.YELLOW);
        for (Thing b : bullets) c.drawRect(b.x - unit * 0.5f, b.y - unit * 2, b.x + unit * 0.5f, b.y + unit * 2, paint);
        for (Thing e : enemies) triangle(c, e.x, e.y, -unit * 5, Color.rgb(255, 80, 90));
        if (safeTimer <= 0 || (int) (safeTimer * 10) % 2 == 0) {
            triangle(c, shipX, shipY, unit * 6, Color.rgb(70, 220, 255));
        }

        paint.setColor(Color.WHITE);
        paint.setTextSize(unit * 6);
        paint.setTextAlign(Paint.Align.LEFT);
        c.drawText("Skor: " + score, unit * 4, unit * 12, paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        c.drawText("Can: " + Math.max(lives, 0), w - unit * 4, unit * 12, paint);

        if (over) {
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(unit * 10);
            c.drawText("OYUN BİTTİ", w / 2, h * 0.42f, paint);
            paint.setTextSize(unit * 6);
            c.drawText("En iyi skor: " + best, w / 2, h * 0.50f, paint);
            c.drawText("Tekrar için dokun", w / 2, h * 0.58f, paint);
        }

        if (running) postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX(), y = event.getY();
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            if (over) reset();
        } else if (event.getAction() == MotionEvent.ACTION_MOVE && !over) {
            shipX = Math.max(unit * 6, Math.min(w - unit * 6, shipX + x - lastTouchX));
            shipY = Math.max(unit * 20, Math.min(h - unit * 8, shipY + y - lastTouchY));
        }
        lastTouchX = x;
        lastTouchY = y;
        return true;
    }
}
