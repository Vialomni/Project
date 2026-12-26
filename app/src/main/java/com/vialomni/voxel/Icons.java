package com.vialomni.voxel;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.vialomni.voxel.core.Items;
import com.vialomni.voxel.core.Stack;
import com.vialomni.voxel.core.Textures;

/** Slot çizimi: hotbar, envanter ve yontma ekranı ortak kullanır. */
final class Icons {
    private static final Bitmap[] icons = new Bitmap[Items.COUNT];
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF inner = new RectF();

    private Icons() {}

    static void slot(Canvas c, RectF r, Stack s, int background) {
        paint.setShadowLayer(0, 0, 0, 0);
        paint.setColor(background);
        c.drawRect(r.left + 2, r.top + 2, r.right - 2, r.bottom - 2, paint);
        if (s != null) item(c, r, s);
    }

    static void item(Canvas c, RectF r, Stack s) {
        if (icons[s.id] == null) icons[s.id] = Bitmap.createBitmap(Textures.icon(s.id), 16, 16, Bitmap.Config.ARGB_8888);
        inner.set(r);
        inner.inset(r.width() * 0.12f, r.height() * 0.12f);
        paint.setColor(0xFFFFFFFF);
        paint.setFilterBitmap(false);
        c.drawBitmap(icons[s.id], null, inner, paint);
        if (s.count > 1) {
            paint.setTextSize(r.height() * 0.32f);
            paint.setTextAlign(Paint.Align.RIGHT);
            paint.setShadowLayer(3, 1, 1, 0xFF000000);
            c.drawText(String.valueOf(s.count), inner.right, inner.bottom, paint);
            paint.setShadowLayer(0, 0, 0, 0);
        }
        if (Items.isTool(s.id) && s.damage > 0) {
            paint.setColor(0xFF50D060);
            c.drawRect(inner.left, inner.bottom - 4,
                    inner.left + inner.width() * (1 - (float) s.damage / Items.durability(s.id)), inner.bottom, paint);
        }
    }
}
