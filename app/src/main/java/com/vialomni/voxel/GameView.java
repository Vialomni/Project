package com.vialomni.voxel;

import android.content.Context;
import android.opengl.GLSurfaceView;

/** Zayıf GPU'lar için ekrandan düşük çözünürlükte çizer; Android görüntüyü büyütür. */
final class GameView extends GLSurfaceView {
    float scale = 0.7f;

    GameView(Context context, Renderer renderer) {
        super(context);
        setEGLContextClientVersion(3);
        setEGLConfigChooser(8, 8, 8, 0, 16, 0);
        setPreserveEGLContextOnPause(true);
        setRenderer(renderer);
    }

    void applyScale() {
        if (getWidth() > 0) {
            getHolder().setFixedSize((int) (getWidth() * scale), (int) (getHeight() * scale));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        applyScale();
    }
}
