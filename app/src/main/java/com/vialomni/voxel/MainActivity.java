package com.vialomni.voxel;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.io.File;

public class MainActivity extends Activity {
    private GameView game;
    private Renderer renderer;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        renderer = new Renderer(new File(getFilesDir(), "dunya.sav"));
        game = new GameView(this, renderer);
        FrameLayout root = new FrameLayout(this);
        root.addView(game);
        CheatView cheat = new CheatView(this, renderer);
        InventoryView inventory = new InventoryView(this, renderer.save);
        root.addView(new Hud(this, renderer, game, cheat, inventory));
        root.addView(cheat);
        root.addView(inventory);
        setContentView(root);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    protected void onPause() {
        super.onPause();
        game.onPause();
        renderer.persist();
    }

    @Override
    protected void onResume() {
        super.onResume();
        game.onResume();
    }
}
