package com.vialomni.voxel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.Textures;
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
    private final Bitmap[] icons = new Bitmap[Items.COUNT];
    private final int[] slots = new int[Items.COUNT];
    private int slotCount, page, pages = 1;
    private static final int PER_PAGE = 8;
    private final KnapView knap;
    private float slotSize;
    private int moveId = -1, lookId = -1, upId = -1, downId = -1, mineId = -1;
    private float mineX, mineY;
    private float startX, startY, stickX, stickY, lookX, lookY;

    Hud(Context context, Renderer renderer, GameView game, KnapView knap) {
        super(context);
        this.knap = knap;
        this.renderer = renderer;
        this.game = game;
        for (int b = 1; b < Items.COUNT; b++) {
            icons[b] = Bitmap.createBitmap(Textures.icon(b), 16, 16, Bitmap.Config.ARGB_8888);
        }
        paint.setFilterBitmap(false);
    }

    /** Envanterde bulunan blok türlerini alt çubuğa dizer. */
    private void layoutSlots() {
        // Aletler başta, sonra eşyalar ve bloklar.
        int[] owned = new int[Items.COUNT];
        int total = 0;
        for (int i = 0; i < Items.COUNT - 1; i++) {
            int item = (Items.FIRST_TOOL + i) % Items.COUNT;
            if (item == 0) item = Items.COUNT - 1;
            if (renderer.save.count(item) > 0) owned[total++] = item;
        }
        for (int item = 1; item < Items.COUNT; item++) {
            boolean listed = false;
            for (int i = 0; i < total; i++) listed |= owned[i] == item;
            if (!listed && renderer.save.count(item) > 0) owned[total++] = item;
        }
        if (renderer.selected == Blocks.AIR || renderer.save.count(renderer.selected) == 0) {
            renderer.selected = total > 0 ? owned[0] : Blocks.AIR;
        }
        pages = Math.max(1, (total + PER_PAGE - 1) / PER_PAGE);
        if (page >= pages) page = 0;
        slotCount = 0;
        for (int i = page * PER_PAGE; i < Math.min(total, (page + 1) * PER_PAGE); i++) slots[slotCount++] = owned[i];
        // Sayfa düğmesi.
        if (pages > 1) slots[slotCount++] = -1;
        float u = Math.min(getWidth(), getHeight()) / 100f;
        slotSize = Math.min(11 * u, (getWidth() - 100 * u) / Math.max(1, slotCount));
    }

    private void slotRect(int i) {
        float left = getWidth() / 2f - slotCount * slotSize / 2 + i * slotSize;
        slot.set(left, getHeight() - slotSize - 8, left + slotSize, getHeight() - 8);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float u = Math.min(w, h) / 100f;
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
        button(c, put, "KOY");
        button(c, fly, renderer.flying ? "Yürü" : "Uç");
        button(c, craft, "Yont");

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

        layoutSlots();
        for (int i = 0; i < slotCount; i++) {
            slotRect(i);
            if (slots[i] < 0) {
                button(c, slot, "»");
                continue;
            }
            paint.setColor(slots[i] == renderer.selected ? 0xFFFFFFFF : 0x88000000);
            c.drawRect(slot, paint);
            slot.inset(slotSize * 0.1f, slotSize * 0.1f);
            paint.setColor(0xFFFFFFFF);
            c.drawBitmap(icons[slots[i]], null, slot, paint);
            paint.setTextSize(slotSize * 0.32f);
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setShadowLayer(3, 1, 1, 0xFF000000);
            c.drawText(String.valueOf(renderer.save.count(slots[i])), slot.right, slot.bottom, paint);
            paint.clearShadowLayer();
            if (Items.isTool(slots[i])) {
                paint.setColor(0xFF50D060);
                c.drawRect(slot.left, slot.bottom - 4, slot.left + slot.width() * renderer.save.health(slots[i]), slot.bottom, paint);
            }
        }
        button(c, dist, "Mesafe: " + renderer.radius);
        button(c, quality, "Kalite: %" + Math.round(game.scale * 100));
        if (moveId >= 0) {
            paint.setColor(0x44FFFFFF);
            c.drawCircle(startX, startY, 14 * u, paint);
            c.drawCircle(startX + stickX * 14 * u, startY + stickY * 14 * u, 6 * u, paint);
        }
        postInvalidateDelayed(50);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked(), index = e.getActionIndex();
        float max = 14 * Math.min(getWidth(), getHeight()) / 100f;
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            float x = e.getX(index), y = e.getY(index);
            int id = e.getPointerId(index);
            int tapped = -3;
            layoutSlots();
            for (int i = 0; i < slotCount; i++) {
                slotRect(i);
                if (slot.contains(x, y)) tapped = slots[i] < 0 ? -2 : slots[i];
            }
            if (tapped == -2) page = (page + 1) % pages;
            else if (tapped >= 0) renderer.selected = tapped;
            else if (up.contains(x, y)) upId = id;
            else if (renderer.flying && down.contains(x, y)) downId = id;
            else if (mine.contains(x, y)) {
                mineId = id;
                mineX = x;
                mineY = y;
            } else if (put.contains(x, y)) renderer.place.set(true);
            else if (fly.contains(x, y)) renderer.flying = !renderer.flying;
            else if (craft.contains(x, y)) {
                moveId = lookId = upId = downId = mineId = -1;
                stickX = stickY = 0;
                knap.open();
            }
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
