package com.vialomni.voxel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import com.vialomni.voxel.core.Blocks;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.SaveData;
import com.vialomni.voxel.core.Stack;
import java.util.ArrayList;

/** GEÇİCİ test menüsü: dokunulan eşyadan verir. */
@SuppressLint("ViewConstructor")
final class CheatView extends View {
    private static final int COLUMNS = 12;
    private final Renderer renderer;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<Integer> items = new ArrayList<>();
    private final RectF r = new RectF(), close = new RectF(), heal = new RectF(), summon = new RectF();
    private float u, cell, left;
    private String message = "Eşyaya dokun: yığınlanan eşyadan 16 tane gelir";

    CheatView(Context context, Renderer renderer) {
        super(context);
        this.renderer = renderer;
        for (int i = 1; i < Items.COUNT; i++)
            if (i != Blocks.WATER && i != Blocks.CAMPFIRE_LIT && i != Blocks.KNAP && i != Blocks.CLAYFORM
                    && i != Blocks.KILN && i != Blocks.KILN_LIT
                    && i != Blocks.FARMLAND && !com.vialomni.voxel.core.Farming.crop(i)) items.add(i);
        setVisibility(GONE);
    }

    void open() {
        setVisibility(VISIBLE);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        u = Math.min(w, h) / 100f;
        int rows = (items.size() + COLUMNS - 1) / COLUMNS;
        cell = Math.min((w - 8 * u) / COLUMNS, (h - 36 * u) / rows);
        left = (w - COLUMNS * cell) / 2;
        heal.set(4 * u, h - 14 * u, 44 * u, h - 3 * u);
        summon.set(48 * u, h - 14 * u, 88 * u, h - 3 * u);
        close.set(w - 28 * u, h - 14 * u, w - 4 * u, h - 3 * u);
    }

    private RectF at(int i) {
        float x = left + i % COLUMNS * cell, y = 14 * u + i / COLUMNS * cell;
        r.set(x, y, x + cell, y + cell);
        return r;
    }

    private void button(Canvas c, RectF b, String text) {
        paint.setColor(0xFF4A4A52);
        c.drawRoundRect(b, 16, 16, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(4 * u);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, b.centerX(), b.centerY() + 1.4f * u, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xEE18181C);
        for (int i = 0; i < items.size(); i++) Icons.slot(c, at(i), new Stack(items.get(i), 1, 0), 0xFF3A3A42);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(4 * u);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(message, getWidth() / 2f, 9 * u, paint);
        button(c, heal, "Can ve tokluk doldur");
        button(c, summon, "Hayvan çağır");
        button(c, close, "Kapat");
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        if (close.contains(x, y)) setVisibility(GONE);
        else if (heal.contains(x, y)) {
            synchronized (renderer.save) {
                renderer.save.vitals.revive();
            }
            message = "Can ve tokluk dolduruldu";
        } else if (summon.contains(x, y)) {
            renderer.summon.set(true);
            message = "Baktığın yöne tavşan ve domuz çağrıldı";
        } else
            for (int i = 0; i < items.size(); i++)
                if (at(i).contains(x, y)) give(items.get(i));
        invalidate();
        return true;
    }

    private void give(int id) {
        int n = Items.max(id) > 1 ? 16 : 1;
        synchronized (renderer.save) {
            int left = renderer.save.inventory.add(id, n);
            message = left == n ? "Envanter dolu" : Items.name(id) + " +" + (n - left);
        }
    }
}
