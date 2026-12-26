package com.vialomni.voxel;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.SaveData;

/** Yontma ekranı: şablonun dışındaki kareler tek tek koparılır. */
@SuppressLint("ViewConstructor")
final class KnapView extends View {
    private static final int LIVES = 3;
    private final SaveData save;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean[] removed = new boolean[64];
    private final RectF close = new RectF(), r = new RectF();
    private final RectF[] materials = {new RectF(), new RectF()};
    private final RectF[] kinds = {new RectF(), new RectF(), new RectF(), new RectF()};
    private int material, kind, lives = LIVES;
    private boolean started;
    private String message = "";
    private float u, gridX, gridY, cell;

    KnapView(Context context, SaveData save) {
        super(context);
        this.save = save;
        setVisibility(GONE);
    }

    void open() {
        message = "Koyu kareleri yont, açık renkli şekil kalsın";
        restart();
        setVisibility(VISIBLE);
        invalidate();
    }

    /** Yarım kalan taş harcanmış sayılır. */
    private void restart() {
        java.util.Arrays.fill(removed, false);
        started = false;
        lives = LIVES;
    }

    private int count(int item) {
        synchronized (save) {
            return save.inventory.count(item);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        u = Math.min(w, h) / 100f;
        cell = 9 * u;
        gridX = w / 2f - 4 * cell;
        gridY = 14 * u;
        for (int i = 0; i < 2; i++) materials[i].set(4 * u, (14 + i * 14) * u, gridX - 6 * u, (26 + i * 14) * u);
        for (int i = 0; i < 4; i++) kinds[i].set(w - gridX + 6 * u, (14 + i * 14) * u, w - 4 * u, (26 + i * 14) * u);
        close.set(4 * u, h - 16 * u, gridX - 6 * u, h - 4 * u);
    }

    private void button(Canvas c, RectF b, String text, boolean active) {
        paint.setColor(active ? 0xFF8A6A3A : 0xFF3A3A40);
        c.drawRoundRect(b, 16, 16, paint);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(4 * u);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, b.centerX(), b.centerY() + 1.4f * u, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(0xEE18181C);
        button(c, materials[0], "Çakmaktaşı: " + count(Items.materialBlock(Items.FLINT)), material == Items.FLINT);
        button(c, materials[1], "Taş: " + count(Items.materialBlock(Items.STONE)), material == Items.STONE);
        for (int i = 0; i < 4; i++) button(c, kinds[i], Items.TOOL_NAMES[i], kind == i);
        button(c, close, "Kapat", false);

        for (int i = 0; i < 64; i++) {
            float x = gridX + i % 8 * cell, y = gridY + i / 8 * cell;
            boolean shape = Items.SHAPES[kind][i / 8].charAt(i % 8) == '#';
            r.set(x + 3, y + 3, x + cell - 3, y + cell - 3);
            if (removed[i]) paint.setColor(0xFF242428);
            else if (material == Items.FLINT) paint.setColor(shape ? 0xFF8C90A8 : 0xFF3E404C);
            else paint.setColor(shape ? 0xFFC4C4C8 : 0xFF66666C);
            c.drawRect(r, paint);
        }
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(4 * u);
        c.drawText("Hata hakkı: " + lives, getWidth() / 2f, 9 * u, paint);
        c.drawText(message, getWidth() / 2f, gridY + 8 * cell + 7 * u, paint);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX(), y = e.getY();
        if (close.contains(x, y)) setVisibility(GONE);
        for (int i = 0; i < 2; i++) if (materials[i].contains(x, y) && material != i) {
            material = i;
            restart();
        }
        for (int i = 0; i < 4; i++) if (kinds[i].contains(x, y) && kind != i) {
            kind = i;
            restart();
        }
        int gx = (int) Math.floor((x - gridX) / cell), gy = (int) Math.floor((y - gridY) / cell);
        if (gx >= 0 && gy >= 0 && gx < 8 && gy < 8) chip(gx, gy);
        invalidate();
        return true;
    }

    private void chip(int x, int y) {
        int i = x + y * 8, stone = Items.materialBlock(material);
        if (removed[i]) return;
        if (!started) {
            synchronized (save) {
                if (save.inventory.count(stone) < 1) {
                    message = "1 " + (material == Items.FLINT ? "çakmaktaşı" : "taş") + " gerek";
                    return;
                }
                save.inventory.remove(stone, 1);
                if (!save.inventory.fits(new int[][]{{Items.head(material, kind), 1}})) {
                    save.inventory.add(stone, 1);
                    message = "Envanter dolu";
                    return;
                }
            }
            started = true;
        }
        if (Items.SHAPES[kind][y].charAt(x) == '#') {
            if (--lives == 0) {
                restart();
                message = "Taş parçalandı";
            } else {
                message = "Dikkat, orası şeklin parçası";
            }
            return;
        }
        removed[i] = true;
        for (int k = 0; k < 64; k++)
            if (!removed[k] && Items.SHAPES[kind][k / 8].charAt(k % 8) != '#') return;
        synchronized (save) {
            save.inventory.add(Items.head(material, kind), 1);
        }
        message = Items.TOOL_NAMES[kind] + " başlığı hazır! Envanterde birleştir.";
        restart();
    }
}
