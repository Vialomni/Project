package com.vialomni.voxel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Sol yarı: hareket çubuğu. Sağ yarı: bakış. Düğmeler: yukarı, aşağı, mesafe, kalite. */
@SuppressLint("ViewConstructor")
final class Hud extends View {
    private final Renderer renderer;
    private final GameView game;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF up = new RectF(), down = new RectF(), dist = new RectF(), quality = new RectF();
    private int moveId = -1, lookId = -1, upId = -1, downId = -1;
    private float startX, startY, stickX, stickY, lookX, lookY;

    Hud(Context context, Renderer renderer, GameView game) {
        super(context);
        this.renderer = renderer;
        this.game = game;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float u = Math.min(w, h) / 100f;
        up.set(w - 20 * u, h - 40 * u, w - 4 * u, h - 24 * u);
        down.set(w - 20 * u, h - 20 * u, w - 4 * u, h - 4 * u);
        dist.set(w - 30 * u, 4 * u, w - 4 * u, 13 * u);
        quality.set(w - 30 * u, 15 * u, w - 4 * u, 24 * u);
    }

    private void button(Canvas c, RectF r, String text) {
        paint.setColor(0x66000000);
        c.drawRoundRect(r, 16, 16, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(Math.min(r.height() * 0.5f, r.width() * 0.2f));
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, r.centerX(), r.centerY() + paint.getTextSize() * 0.35f, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        float u = Math.min(getWidth(), getHeight()) / 100f;
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(3.2f * u);
        paint.setColor(0xFFFFFFFF);
        paint.setShadowLayer(3, 1, 1, 0xFF000000);
        c.drawText(renderer.status, 4 * u, 8 * u, paint);
        c.drawText(renderer.position, 4 * u, 13 * u, paint);
        paint.clearShadowLayer();
        button(c, up, "YUKARI");
        button(c, down, "AŞAĞI");
        button(c, dist, "Mesafe: " + renderer.radius);
        button(c, quality, "Kalite: %" + Math.round(game.scale * 100));
        if (moveId >= 0) {
            paint.setColor(0x44FFFFFF);
            c.drawCircle(startX, startY, 14 * u, paint);
            c.drawCircle(startX + stickX * 14 * u, startY + stickY * 14 * u, 6 * u, paint);
        }
        postInvalidateDelayed(200);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked(), index = e.getActionIndex();
        float max = 14 * Math.min(getWidth(), getHeight()) / 100f;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            float x = e.getX(index), y = e.getY(index);
            int id = e.getPointerId(index);
            if (up.contains(x, y)) upId = id;
            else if (down.contains(x, y)) downId = id;
            else if (dist.contains(x, y)) renderer.radius = renderer.radius >= 6 ? 3 : renderer.radius + 1;
            else if (quality.contains(x, y)) {
                game.scale = game.scale > 0.9f ? 0.5f : game.scale > 0.6f ? 1f : 0.7f;
                game.applyScale();
            } else if (x < getWidth() / 2f && moveId < 0) {
                moveId = id;
                startX = x;
                startY = y;
            } else if (lookId < 0) {
                lookId = id;
                lookX = x;
                lookY = y;
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < e.getPointerCount(); i++) {
                int id = e.getPointerId(i);
                if (id == moveId) {
                    stickX = Math.max(-1, Math.min(1, (e.getX(i) - startX) / max));
                    stickY = Math.max(-1, Math.min(1, (e.getY(i) - startY) / max));
                } else if (id == lookId) {
                    renderer.look(e.getX(i) - lookX, e.getY(i) - lookY, getWidth());
                    lookX = e.getX(i);
                    lookY = e.getY(i);
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            int id = e.getPointerId(index);
            boolean all = action == MotionEvent.ACTION_CANCEL;
            if (all || id == moveId) {
                moveId = -1;
                stickX = stickY = 0;
            }
            if (all || id == lookId) lookId = -1;
            if (all || id == upId) upId = -1;
            if (all || id == downId) downId = -1;
        }
        renderer.moveX = stickX;
        renderer.moveZ = -stickY;
        renderer.moveY = (upId >= 0 ? 1 : 0) - (downId >= 0 ? 1 : 0);
        invalidate();
        return true;
    }
}
