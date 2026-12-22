package com.kivrim.oyun;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.MotionEvent;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Kaybetme, kesinti, ekran boyutu ve gezinme davranışları. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi")
public class AppTest extends Player {
    private static final int KARA_DELIKLI = 10;
    @Test public void kaybetmeVeIpucu() throws Exception {
        start();
        v.completed[0] = KARA_DELIKLI;
        v.openLevel(0, KARA_DELIKLI);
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
        v.openLevel(0, 0);
        draw(false, 300, 1500, 340, 1350);
        ctl.pause();
        assertEquals("duraklatınca yarım çizim iptal", Sim.State.READY, v.sim.state);
        ctl.resume();
        v.setRunning(false);
        draw(false, 300, 1500, 340, 1350);
        ctl.get().onBackPressed();
        assertEquals("önce gezegenin bölümlerine dönülür", GameView.Screen.STAGE, v.screen);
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
        v.openLevel(0, 0);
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
        v.openLevel(0, KARA_DELIKLI);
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
        v.completed[0] = KARA_DELIKLI;
        v.openLevel(0, KARA_DELIKLI);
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
            Space.nebula(1080, 2400, i, i);
            best = Math.min(best, System.nanoTime() - t0);
        }
        long g0 = System.nanoTime();
        Space.galaxy(768);
        System.out.println("bulutsu ms: " + best / 1000000 + ", galaksi ms: " + (System.nanoTime() - g0) / 1000000);
        assertTrue(best < 250_000_000L);
    }

    @Test public void rastgeleDokunuslar() {
        start();
        java.util.Arrays.fill(v.completed, 50);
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
        assertTrue("gezegenler ses düğmesine taşmamalı", v.planets[7].bottom <= v.soundBtn.top);
        assertTrue("bölümler ekrana sığmalı", v.cards[49].bottom <= 1280);
        assertTrue("parmakla basılabilir boy", v.cards[0].height() >= 72);
        shot("9-kucuk-menu");
        v.openStage(4);
        run(1);
        shot("9-kucuk-etap");
        v.openLevel(0, KARA_DELIKLI);
        run(1);
        shot("9-kucuk-oyun");
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi") public void tablet() throws Exception {
        start(1600, 2560);
        shot("9-tablet-menu");
        v.openLevel(0, 1);
        run(1);
        shot("9-tablet-oyun");
    }

    @Test public void gezegenKilitleriVeEskiKayit() {
        android.content.SharedPreferences.Editor e = org.robolectric.RuntimeEnvironment.getApplication()
                .getSharedPreferences("kivrim", 0).edit();
        e.putInt("tamamlanan2", 21).apply();
        start();
        assertEquals("eski sürümün ilerlemesi Merkür'e taşınır", 16, v.completed[0]);
        assertFalse(v.stageOpen(1));
        v.completed[0] = GameView.TO_UNLOCK;
        assertTrue(v.stageOpen(1));
        assertFalse(v.stageOpen(2));
        tap(v.planets[1]);
        assertEquals(1, v.stage);
        tap(v.cards[0]);
        assertEquals(GameView.Screen.GAME, v.screen);
        v.goBack();
        v.goBack();
        assertEquals("son oynanan gezegenden devam", 50, v.nextLevel());
    }

    /** Her unsur bütün telefonlarda çökmeden çizilmeli; kare süresi de ölçülür. */
    @Test public void yeniUnsurlarCizilir() throws Exception {
        start();
        Canvas c = new Canvas(Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888));
        for (int s = 0; s < 8; s++) {
            v.openLevel(s, 49);
            draw(true, v.stages[s][49].solution);
            long t0 = System.nanoTime();
            for (int k = 0; k < 40; k++) { v.advance(1 / 60f); v.render(c); }
            System.out.println(Levels.STAGES[s] + " kare ms: " + (System.nanoTime() - t0) / 40000000);
        }
    }
}
