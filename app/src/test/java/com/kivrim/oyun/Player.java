package com.kivrim.oyun;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;

/** Uygulamayı açıp gerçek dokunuş olaylarıyla kullanan testlerin ortak parçaları. */
abstract class Player {
    GameView v;
    long t = 1000;
    ActivityController<MainActivity> ctl;

    void start(int w, int h) {
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        v = ctl.get().view;
        v.setRunning(false);
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        run(1);
    }

    void start() { start(1080, 2400); }

    void run(float s) { for (float a = 0; a < s; a += 1 / 60f) v.advance(1 / 60f); }

    void touch(int action, double x, double y) {
        MotionEvent e = MotionEvent.obtain(t, t, action, (float) x, (float) y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
        t += 16;
    }

    void tap(RectF r) { touch(MotionEvent.ACTION_DOWN, r.centerX(), r.centerY()); touch(MotionEvent.ACTION_UP, r.centerX(), r.centerY()); }

    void draw(boolean release, double... p) {
        touch(MotionEvent.ACTION_DOWN, v.offX + p[0] * v.scale, v.offY + p[1] * v.scale);
        for (int i = 2; i < p.length; i += 2)
            for (int k = 1; k <= 3; k++)
                touch(MotionEvent.ACTION_MOVE, v.offX + (p[i - 2] + (p[i] - p[i - 2]) * k / 3) * v.scale, v.offY + (p[i - 1] + (p[i + 1] - p[i - 1]) * k / 3) * v.scale);
        if (release) touch(MotionEvent.ACTION_UP, 0, 0);
    }

    void shot(String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.render(new Canvas(b));
        File dir = new File(System.getProperty("shots", "build/shots"));
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name + ".jpg"))) { b.compress(Bitmap.CompressFormat.JPEG, 85, o); }
    }

    /** Açık olan ilk bölümden başlayıp verilen etapların bütün bölümlerini dokunarak oynar. */
    void playStages(int first, int last) throws Exception {
        for (int s = first; s <= last; s++) {
            for (int l = 0; l < 50; l++) {
                assertEquals(s, v.stage);
                assertEquals(l, v.levelIndex);
                boolean pics = l % 24 == 0 || l == 49;
                String name = (s + 1) + "-" + (l + 1);
                run(1);
                if (pics) shot("2-bolum" + name + "-hazir");
                draw(false, v.stages[s][l].solution);
                if (pics) shot("3-bolum" + name + "-cizim");
                touch(MotionEvent.ACTION_UP, 0, 0);
                run(0.7f);
                if (pics) shot("4-bolum" + name + "-ucus");
                for (int k = 0; k < 900 && v.sim.state != Sim.State.WON; k++) v.advance(1 / 60f);
                assertEquals(name, Sim.State.WON, v.sim.state);
                run(1.4f);
                if (pics) shot("5-bolum" + name + "-takimyildiz");
                run(4);
                assertEquals(l + 1, v.completed[s]);
                if (l == 0 || l == 49) shot("5-bolum" + name + "-kazandi");
                tap(v.nextBtn);
            }
            if (s == last) break;
            assertEquals("etap bitince sıradaki gezegen", GameView.Screen.STAGE, v.screen);
            assertEquals(s + 1, v.stage);
            run(1);
            shot("6-etap" + (s + 1));
            tap(v.cards[1]);
            assertEquals("kilitli bölüm açılmamalı", GameView.Screen.STAGE, v.screen);
            tap(v.cards[0]);
        }
    }
}
