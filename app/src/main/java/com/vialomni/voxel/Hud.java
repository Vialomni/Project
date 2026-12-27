package com.vialomni.voxel;

import android.annotation.SuppressLint;
import android.content.Context;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.Inventory;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.Vitals;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Sol yarı: hareket çubuğu. Sağ yarı: bakış. Altta envanter çubuğu. */
@SuppressLint("ViewConstructor")
final class Hud extends View {
    private final Renderer renderer;
    private final GameView game;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF up = new RectF(), down = new RectF(), dist = new RectF(), quality = new RectF(),
            mine = new RectF(), put = new RectF(), fly = new RectF(), craft = new RectF(), slot = new RectF();
    private final InventoryView bag;
    private final CheatView cheat;
    private final RectF cheatButton = new RectF();
    private final RectF[] choices = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};
    private boolean choosing;       // alet başlığı seçimi açık
    private long moveTime, lookTime;
    private float lookStartX, lookStartY;
    private final TimePanel timePanel;
    private float slotSize;
    private int moveId = -1, lookId = -1, upId = -1, downId = -1, mineId = -1;
    private float mineX, mineY;
    private float startX, startY, stickX, stickY, lookX, lookY;

    Hud(Context context, Renderer renderer, GameView game, CheatView cheat,
            InventoryView bag) {
        super(context);
        this.cheat = cheat;
        this.bag = bag;
        this.renderer = renderer;
        this.game = game;
        timePanel = new TimePanel(renderer);
    }

    /** 0..8 hotbar, 9 envanter düğmesi. */
    private void slotRect(int i) {
        float u = Math.min(getWidth(), getHeight()) / 100f;
        slotSize = Math.min(11 * u, (getWidth() - 96 * u) / 10);
        float left = getWidth() / 2f - 5 * slotSize + i * slotSize;
        slot.set(left, getHeight() - slotSize - 8, left + slotSize, getHeight() - 8);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float u = Math.min(w, h) / 100f;
        timePanel.layout(w, h);
        cheatButton.set(32 * u, 16 * u, 56 * u, 25 * u);
        for (int i = 0; i < 5; i++) choices[i].set(w / 2f - 53 * u + i * 21.5f * u, h / 2f - 8 * u,
                w / 2f - 33.5f * u + i * 21.5f * u, h / 2f + 8 * u);
        up.set(w - 22 * u, h - 22 * u, w - 4 * u, h - 4 * u);
        down.set(w - 22 * u, h - 42 * u, w - 4 * u, h - 24 * u);
        mine.set(w - 44 * u, h - 32 * u, w - 26 * u, h - 14 * u);
        put.set(w - 22 * u, h - 64 * u, w - 4 * u, h - 46 * u);
        fly.set(w - 30 * u, 26 * u, w - 4 * u, 35 * u);
        craft.set(w - 30 * u, 37 * u, w - 4 * u, 46 * u);
        put.set(w - 44 * u, h - 52 * u, w - 26 * u, h - 34 * u);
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
        if (renderer.underwater) c.drawColor(0x552060C0);
        button(c, up, renderer.flying ? "YUKARI" : "ZIPLA");
        if (renderer.flying) button(c, down, "AŞAĞI");
        button(c, mine, "KIR");
        button(c, put, renderer.action);
        button(c, fly, renderer.flying ? "Yürü" : "Uç");
        if (!renderer.formAction.isEmpty()) button(c, craft, renderer.formAction);
        button(c, cheatButton, "Hile");

        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        paint.setColor(0xFFFFFFFF);
        c.drawRect(cx - 2 * u, cy - 0.25f * u, cx + 2 * u, cy + 0.25f * u, paint);
        c.drawRect(cx - 0.25f * u, cy - 2 * u, cx + 0.25f * u, cy + 2 * u, paint);
        if (renderer.progress > 0) {
            c.drawRect(cx - 8 * u, cy + 5 * u, cx - 8 * u + 16 * u * Math.min(1, renderer.progress), cy + 6.5f * u, paint);
        }

        if (!renderer.hint.isEmpty()) {
            paint.setColor(0xFFFFFFFF);
            paint.setTextSize(4 * u);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setShadowLayer(3, 1, 1, 0xFF000000);
            c.drawText(renderer.hint, cx, cy + 12 * u, paint);
            paint.clearShadowLayer();
        }

        synchronized (renderer.save) {
            for (int i = 0; i < Inventory.HOTBAR; i++) {
                slotRect(i);
                Icons.slot(c, slot, renderer.save.inventory.slots[i], i == renderer.selected ? 0xCCFFFFFF : 0x77000000);
            }
        }
        slotRect(9);
        button(c, slot, "ENV");
        vitals(c, u);
        if (renderer.hurt > 0) c.drawColor(0x55C00000);
        int[] p = renderer.openChest.getAndSet(null);
        if (p != null) {
            release();
            bag.open(renderer.save.chest(p[0], p[1], p[2]), p[3]);
        }
        button(c, dist, "Mesafe: " + renderer.radius);
        button(c, quality, "Kalite: %" + Math.round(game.scale * 100));
        if (!renderer.formAction.equals("Yont")) choosing = false;
        if (choosing)
            for (int i = 0; i < Items.KINDS; i++) button(c, choices[i], Items.TOOL_NAMES[i]);
        timePanel.draw(c);
        if (moveId >= 0) {
            paint.setColor(0x44FFFFFF);
            c.drawCircle(startX, startY, 14 * u, paint);
            c.drawCircle(startX + stickX * 14 * u, startY + stickY * 14 * u, 6 * u, paint);
        }
        postInvalidateDelayed(50);
    }

    /** Hotbar üstünde can (solda), tokluk (sağda) ve su altında nefes. */
    private void vitals(Canvas c, float u) {
        Vitals v = renderer.save.vitals;
        slotRect(0);
        float left = slot.left, top = slot.top - 4 * u;
        slotRect(8);
        float right = slot.right, width = (right - left) * 0.47f;
        bar(c, left, top, width, u, v.health / Vitals.MAX, 0xFFD83A3A, "Can " + (int) Math.ceil(v.health));
        bar(c, right - width, top, width, u, v.hunger / Vitals.MAX, 0xFFD89030, "Tokluk " + (int) Math.ceil(v.hunger));
        if (v.breath < Vitals.BREATH)
            bar(c, right - width, top - 4 * u, width, u, v.breath / Vitals.BREATH, 0xFF3A90D8, "Nefes");
    }

    private void bar(Canvas c, float x, float y, float w, float u, float part, int color, String text) {
        paint.setColor(0x88000000);
        c.drawRect(x, y, x + w, y + 3 * u, paint);
        paint.setColor(color);
        c.drawRect(x, y, x + w * Math.max(0, Math.min(1, part)), y + 3 * u, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(2.6f * u);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, x + w / 2, y + 2.4f * u, paint);
    }

    /** Başka ekran açılırken basılı kontrolleri bırakır. */
    private void release() {
        moveId = lookId = upId = downId = mineId = -1;
        stickX = stickY = 0;
        renderer.moveX = renderer.moveZ = 0;
        renderer.jump = renderer.down = renderer.breaking = false;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked(), index = e.getActionIndex();
        float max = 14 * Math.min(getWidth(), getHeight()) / 100f;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            float x = e.getX(index), y = e.getY(index);
            int id = e.getPointerId(index);
            int tapped = -1;
            for (int i = 0; i <= 9; i++) {
                slotRect(i);
                if (slot.contains(x, y)) tapped = i;
            }
            if (choosing) {
                for (int i = 0; i < Items.KINDS; i++) if (choices[i].contains(x, y)) renderer.form.set(i);
                choosing = false;
                return true;
            }
            if (tapped == 9) {
                release();
                bag.open(null, 9);
            } else if (tapped >= 0) renderer.selected = tapped;
            else if (timePanel.tap(x, y)) { /* panel kendi işini yaptı */ }
            else if (up.contains(x, y)) upId = id;
            else if (renderer.flying && down.contains(x, y)) downId = id;
            else if (mine.contains(x, y)) {
                mineId = id;
                mineX = x;
                mineY = y;
            } else if (put.contains(x, y)) renderer.place.set(true);
            else if (fly.contains(x, y)) renderer.flying = !renderer.flying;
            else if (craft.contains(x, y) && !renderer.formAction.isEmpty()) {
                if (renderer.formAction.equals("Yont")) choosing = true;
                else renderer.form.set(0);
            } else if (cheatButton.contains(x, y)) {
                release();
                cheat.open();
            }
            else if (dist.contains(x, y)) renderer.radius = renderer.radius >= 6 ? 3 : renderer.radius + 1;
            else if (quality.contains(x, y)) {
                game.scale = game.scale > 0.9f ? 0.5f : game.scale > 0.6f ? 1f : 0.7f;
                game.applyScale();
            } else if (x < getWidth() / 2f && moveId < 0) {
                moveId = id;
                startX = x;
                startY = y;
                moveTime = e.getEventTime();
            } else if (lookId < 0) {
                lookId = id;
                lookX = lookStartX = x;
                lookY = lookStartY = y;
                lookTime = e.getEventTime();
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
                } else if (id == mineId) {
                    // KIR basılıyken aynı parmakla bakış da döndürülebilir.
                    renderer.look(e.getX(i) - mineX, e.getY(i) - mineY, getWidth());
                    mineX = e.getX(i);
                    mineY = e.getY(i);
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            int id = e.getPointerId(index);
            boolean all = action == MotionEvent.ACTION_CANCEL;
            // Kısa, kıpırtısız dokunuş: yontma ya da kil parçası seçimi.
            if (!all && (id == moveId || id == lookId)) {
                boolean move = id == moveId;
                float x = e.getX(index), y = e.getY(index), slack = max * 0.25f;
                if (e.getEventTime() - (move ? moveTime : lookTime) < 300
                        && Math.abs(x - (move ? startX : lookStartX)) < slack
                        && Math.abs(y - (move ? startY : lookStartY)) < slack)
                    renderer.tap.set(new float[]{x / getWidth(), y / getHeight()});
            }
            if (all || id == moveId) {
                moveId = -1;
                stickX = stickY = 0;
            }
            if (all || id == lookId) lookId = -1;
            if (all || id == upId) upId = -1;
            if (all || id == downId) downId = -1;
            if (all || id == mineId) mineId = -1;
        }
        renderer.moveX = stickX;
        renderer.moveZ = -stickY;
        renderer.jump = upId >= 0;
        renderer.down = downId >= 0;
        renderer.breaking = mineId >= 0;
        invalidate();
        return true;
    }
}
