package com.vialomni.voxel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import com.vialomni.voxel.core.Inventory;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.Recipes;
import com.vialomni.voxel.core.SaveData;
import com.vialomni.voxel.core.Stack;

/** Solda çanta slotları, ortada envanter, sağda birleştirme alanı ya da sandık. */
@SuppressLint("ViewConstructor")
final class InventoryView extends View {
    private final SaveData save;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF(), close = new RectF();
    private Stack[] chest;
    private int shown;              // yandaki kutunun görünen slot sayısı
    private float u, cell, touchX, touchY;

    InventoryView(Context context, SaveData save) {
        super(context);
        this.save = save;
        setVisibility(GONE);
    }

    void open(Stack[] chest, int shown) {
        this.chest = chest;
        this.shown = shown;
        setVisibility(VISIBLE);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        u = Math.min(h / 100f, w / 176f);
        cell = 11 * u;
        close.set(w - 24 * u, 2 * u, w - 3 * u, 12 * u);
    }

    private RectF at(float x, float y) {
        r.set(x, y, x + cell, y + cell);
        return r;
    }

    private RectF bag(int i) { return at(3 * u, 20 * u + i * cell); }

    private RectF slot(int i) {
        if (i < Inventory.HOTBAR) return at(18 * u + i * cell, 58 * u);
        int k = i - Inventory.HOTBAR;
        return at(18 * u + (k % 9) * cell, 20 * u + (k / 9) * cell);
    }

    private RectF side(int i) {
        int columns = chest != null ? 4 : 3;
        return at(getWidth() - columns * cell - 3 * u + (i % columns) * cell, 20 * u + (i / columns) * cell);
    }

    private RectF result() { return at(getWidth() - 2 * cell - 3 * u, 58 * u); }

    private void text(Canvas c, String s, float x, float y, float size, Paint.Align align) {
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(size * u);
        paint.setTextAlign(align);
        c.drawText(s, x, y, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xEE18181C);
        synchronized (save) {
            Inventory inv = save.inventory;
            text(c, "Envanter", 18 * u, 10 * u, 5, Paint.Align.LEFT);
            text(c, "Çanta", 3 * u, 18 * u, 3.5f, Paint.Align.LEFT);
            for (int i = 0; i < Inventory.BAGS; i++) Icons.slot(c, bag(i), inv.bags[i], 0xFF5A4630);
            for (int i = 0; i < inv.slots.length; i++)
                if (inv.active(i)) Icons.slot(c, slot(i), inv.slots[i], i < Inventory.HOTBAR ? 0xFF55555E : 0xFF3A3A42);
            float right = side(0).left;
            text(c, chest == null ? "Birleştir" : shown < 16 ? "Çömlek" : "Sandık", right, 18 * u, 3.5f, Paint.Align.LEFT);
            Stack[] box = chest != null ? chest : inv.grid;
            for (int i = 0; i < shown; i++) Icons.slot(c, side(i), box[i], 0xFF3A3A42);
            if (chest == null) {
                Recipes.Recipe recipe = Recipes.match(inv.grid);
                RectF out = result();
                text(c, "→", out.left - 3 * u, out.centerY() + 2 * u, 6, Paint.Align.RIGHT);
                Icons.slot(c, out, recipe == null ? null : new Stack(recipe.result, recipe.count, 0), 0xFF8A6A3A);
                if (recipe != null) text(c, Items.name(recipe.result), getWidth() - 3 * u, 75 * u, 3.5f, Paint.Align.RIGHT);
            }
            text(c, "4 kuru ot + 3 çubuk = kamp ateşi   ·   3 çubuk = ateş çubuğu", 3 * u, 76 * u, 3.5f, Paint.Align.LEFT);
            text(c, "3 lif = ip   ·   4 ip = sepet   ·   6 ip + 4 çubuk = sandık", 3 * u, 82 * u, 3.5f, Paint.Align.LEFT);
            text(c, "Bıçak: başlık + çubuk   ·   Diğer aletler: başlık + çubuk + ip   ·   3 tane = hamur", 3 * u, 88 * u, 3.5f, Paint.Align.LEFT);
            text(c, "Dokun: al/bırak   ·   Basılı tut: yarısını al / bir tane bırak", 3 * u, 94 * u, 3.5f, Paint.Align.LEFT);
            if (inv.held != null) {
                text(c, Items.name(inv.held.id), 50 * u, 10 * u, 4, Paint.Align.LEFT);
                r.set(touchX - cell / 2, touchY - cell, touchX + cell / 2, touchY);
                Icons.item(c, r, inv.held);
            }
        }
        paint.setColor(0xFF3A3A42);
        c.drawRoundRect(close, 16, 16, paint);
        text(c, "Kapat", close.centerX(), close.centerY() + 1.5f * u, 4, Paint.Align.CENTER);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        touchX = e.getX();
        touchY = e.getY();
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            boolean single = e.getEventTime() - e.getDownTime() > 350;
            synchronized (save) {
                tap(touchX, touchY, single);
            }
        }
        invalidate();
        return true;
    }

    private void tap(float x, float y, boolean single) {
        Inventory inv = save.inventory;
        if (close.contains(x, y)) {
            inv.release();
            setVisibility(GONE);
            return;
        }
        for (int i = 0; i < Inventory.BAGS; i++) if (bag(i).contains(x, y)) inv.clickBag(i);
        for (int i = 0; i < inv.slots.length; i++)
            if (inv.active(i) && slot(i).contains(x, y)) inv.click(inv.slots, i, single);
        Stack[] box = chest != null ? chest : inv.grid;
        for (int i = 0; i < shown; i++) if (side(i).contains(x, y)) inv.click(box, i, single);
        if (chest == null && result().contains(x, y)) inv.craft();
    }
}
