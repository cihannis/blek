package com.kivrim.oyun;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Uygulamayı gerçek dokunuş olaylarıyla baştan sona oynar ve ekran görüntüsü alır. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi")
public class AppTest {
    private static final int KARA_DELIKLI = 10;
    private GameView v;
    private long t = 1000;
    private ActivityController<MainActivity> ctl;

    private void start(int w, int h) {
        ctl = Robolectric.buildActivity(MainActivity.class).setup();
        v = ctl.get().view;
        v.setRunning(false);
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        run(1);
    }

    private void start() { start(1080, 2400); }

    private void run(float s) { for (float a = 0; a < s; a += 1 / 60f) v.advance(1 / 60f); }

    private void touch(int action, float x, float y) {
        MotionEvent e = MotionEvent.obtain(t, t, action, x, y, 0);
        v.dispatchTouchEvent(e);
        e.recycle();
        t += 16;
    }

    private void tap(RectF r) { touch(MotionEvent.ACTION_DOWN, r.centerX(), r.centerY()); touch(MotionEvent.ACTION_UP, r.centerX(), r.centerY()); }

    private void draw(boolean release, float... p) {
        touch(MotionEvent.ACTION_DOWN, v.offX + p[0] * v.scale, v.offY + p[1] * v.scale);
        for (int i = 2; i < p.length; i += 2)
            for (int k = 1; k <= 3; k++)
                touch(MotionEvent.ACTION_MOVE, v.offX + (p[i - 2] + (p[i] - p[i - 2]) * k / 3) * v.scale, v.offY + (p[i - 1] + (p[i + 1] - p[i - 1]) * k / 3) * v.scale);
        if (release) touch(MotionEvent.ACTION_UP, 0, 0);
    }

    private void shot(String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.render(new Canvas(b));
        File dir = new File(System.getProperty("shots", "build/shots"));
        dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void tumOyunBastanSona() throws Exception {
        start();
        shot("1-menu");
        tap(v.cards[1]);
        assertEquals("kilitli bölüm açılmamalı", GameView.Screen.MENU, v.screen);
        tap(v.playBtn);
        for (int l = 0; l < Levels.ALL.length; l++) {
            assertEquals(l, v.levelIndex);
            run(1);
            shot("2-bolum" + (l + 1) + "-hazir");
            draw(false, Levels.ALL[l].solution);
            shot("3-bolum" + (l + 1) + "-cizim");
            touch(MotionEvent.ACTION_UP, 0, 0);
            run(0.7f);
            shot("4-bolum" + (l + 1) + "-ucus");
            for (int k = 0; k < 600 && v.sim.state != Sim.State.WON; k++) v.advance(1 / 60f);
            run(1.4f);
            shot("5-bolum" + (l + 1) + "-takimyildiz");
            run(4);
            assertEquals(Sim.State.WON, v.sim.state);
            assertEquals(l + 1, v.completed);
            shot("5-bolum" + (l + 1) + "-kazandi");
            tap(v.nextBtn);
        }
        assertEquals(GameView.Screen.MENU, v.screen);
        run(1);
        shot("6-menu-bitti");
        ctl.pause().stop().destroy();
        start();
        assertEquals("ilerleme kaydedilmeli", Levels.ALL.length, v.completed);
    }

    @Test public void kaybetmeVeIpucu() throws Exception {
        start();
        v.completed = KARA_DELIKLI;
        v.openLevel(KARA_DELIKLI);
        run(1);
        tap(v.hintBtn);
        assertFalse("ipucu düğmesi henüz etkin değil", v.hintOn);
        v.sim.cancel();
        for (int i = 0; i < 2; i++) {
            draw(true, 500, 1500, 500, 1300);
            for (int k = 0; k < 300 && v.sim.state == Sim.State.FLYING; k++) v.advance(1 / 60f);
            run(0.2f);
            if (i == 0) shot("7-karadelik");
            assertEquals(Sim.State.LOST, v.sim.state);
            run(3);
            assertEquals("yıldızlar sönüp yeni denemeye hazır olmalı", Sim.State.READY, v.sim.state);
            assertEquals(0, v.sim.litCount);
            assertEquals(i + 1, v.losses);
        }
        assertEquals(2, v.attempts);
        tap(v.hintBtn);
        assertTrue(v.hintOn);
        run(0.7f);
        shot("8-ipucu");
    }

    @Test public void kesintilerCokmeyeYolAcmaz() {
        start();
        v.openLevel(0);
        draw(false, 300, 1500, 340, 1350);
        ctl.pause();
        assertEquals("duraklatınca yarım çizim iptal", Sim.State.READY, v.sim.state);
        ctl.resume();
        v.setRunning(false);
        draw(false, 300, 1500, 340, 1350);
        ctl.get().onBackPressed();
        assertEquals(GameView.Screen.MENU, v.screen);
        touch(MotionEvent.ACTION_MOVE, 500, 500);
        touch(MotionEvent.ACTION_UP, 500, 500);
        assertFalse(ctl.get().isFinishing());
        ctl.get().onBackPressed();
        assertTrue(ctl.get().isFinishing());
    }

    @Test public void ikinciParmakCizimiBozmaz() {
        start();
        v.openLevel(0);
        draw(false, 300, 1500, 340, 1350);
        MotionEvent.PointerProperties[] pp = {new MotionEvent.PointerProperties(), new MotionEvent.PointerProperties()};
        MotionEvent.PointerCoords[] pc = {new MotionEvent.PointerCoords(), new MotionEvent.PointerCoords()};
        pp[1].id = 1;
        pc[1].x = 900;
        pc[0].x = v.offX + 340 * v.scale;
        pc[0].y = v.offY + 1350 * v.scale;
        for (int a : new int[] {MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP})
            v.dispatchTouchEvent(MotionEvent.obtain(t, t, a | 1 << 8, 2, pp, pc, 0, 0, 1, 1, 0, 0, 0, 0));
        assertEquals(Sim.State.DRAWING, v.sim.state);
        touch(MotionEvent.ACTION_UP, 0, 0);
        assertEquals(Sim.State.FLYING, v.sim.state);
    }

    @Test public void centikDugmeleriOrtmez() throws Exception {
        start();
        v.openLevel(KARA_DELIKLI);
        run(1);
        v.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().setDisplayCutout(new android.view.DisplayCutout(
                android.graphics.Insets.of(0, 120, 0, 0), null, new android.graphics.Rect(490, 0, 590, 120), null, null)).build());
        assertTrue(v.backBtn.top >= 120);
        assertTrue("yıldızlar ekranda kalmalı", v.offY >= 120);
        shot("9-centik");
    }

    /** Eski iz, çizim ile bırakma arasında hiç kare çizilmese de tam görünmeli. */
    @Test public void oncekiCizimGorunur() throws Exception {
        start();
        v.completed = KARA_DELIKLI;
        v.openLevel(KARA_DELIKLI);
        run(1);
        draw(true, 200, 1500, 200, 1300);
        run(12);
        assertEquals(1, v.losses);
        Bitmap b = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        v.render(new Canvas(b));
        int bright = 0;
        for (int y = 1310; y < 1490; y++) {
            int c = b.getPixel((int) (v.offX + 200 * v.scale), (int) (v.offY + y * v.scale));
            if (android.graphics.Color.red(c) > 90) bright++;
        }
        assertTrue("parlak nokta: " + bright, bright > 40);
    }

    @Test public void gokyuzuHizliUretilir() {
        start();
        long best = Long.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            long t0 = System.nanoTime();
            Space.nebula(1080, 2400, i);
            best = Math.min(best, System.nanoTime() - t0);
        }
        long g0 = System.nanoTime();
        Space.galaxy(768);
        System.out.println("bulutsu ms: " + best / 1000000 + ", galaksi ms: " + (System.nanoTime() - g0) / 1000000);
        assertTrue(best < 250_000_000L);
    }

    @Test public void rastgeleDokunuslar() {
        start();
        v.completed = Levels.ALL.length;
        java.util.Random r = new java.util.Random(42);
        Canvas c = new Canvas(Bitmap.createBitmap(108, 240, Bitmap.Config.ARGB_8888));
        for (int i = 0; i < 30000; i++) {
            int a = r.nextInt(12);
            touch(a == 0 ? 0 : a == 1 ? 1 : a == 2 ? 3 : 2, r.nextFloat() * 1080, r.nextFloat() * 2400);
            v.advance(r.nextFloat() * 0.05f);
            if (i % 200 == 0) v.render(c);
            if (r.nextInt(500) == 0) v.goBack();
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") public void kucukEkran() throws Exception {
        start(720, 1280);
        assertTrue("bölümler ses düğmesine taşmamalı", v.cards[Levels.ALL.length - 1].bottom <= v.soundBtn.top);
        shot("9-kucuk-menu");
        v.openLevel(KARA_DELIKLI);
        run(1);
        shot("9-kucuk-oyun");
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi") public void tablet() throws Exception {
        start(1600, 2560);
        shot("9-tablet-menu");
        v.openLevel(1);
        run(1);
        shot("9-tablet-oyun");
    }
}
