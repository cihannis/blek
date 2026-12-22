package com.kivrim.oyun;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

/** Oyun kurallarının ve bölümlerin testleri. */
public class SimTest {
    private static class Log implements Sim.Listener {
        int launches, bounces, wins, losses, hole = -2;
        public void onLaunch() { launches++; }
        public void onStar(int i, int n) { }
        public void onBounce(float x, float y) { bounces++; }
        public void onWin() { wins++; }
        public void onLost(int t) { losses++; hole = t; }
    }

    private static Sim play(Level l, Log log, float dt, int ms, float... p) {
        Sim s = new Sim(l, log);
        if (!s.begin(p[0], p[1], 0)) return s;
        for (int i = 2; i < p.length; i += 2) s.drag(p[i], p[i + 1], i * ms);
        s.end();
        for (int i = 0; s.moving && i < 100000; i++) s.update(dt);
        assertFalse("çizgi sonunda durmalı", s.moving);
        return s;
    }

    private static Level level(float[][] stars, float[][] holes) { return new Level("", "", stars, holes, new float[0]); }

    @Test public void ipuclariHerHizdaCozer() {
        for (Level l : Levels.ALL)
            for (float dt : new float[] {0.004f, 1 / 60f, 0.05f})
                for (int ms : new int[] {0, 3, 16, 200}) {
                    Log log = new Log();
                    assertEquals(l.name, Sim.State.WON, play(l, log, dt, ms, l.solution).state);
                    assertEquals(1, log.wins);
                    assertEquals(0, log.losses);
                    assertEquals(1, log.launches);
                }
    }

    /** El titremesi, kayma ve boy farkı olsa da ipucunu izleyen oyuncu makul sıklıkta başarmalı. */
    @Test public void ipucuElleCizilebilir() {
        for (Level l : Levels.ALL) {
            Random r = new Random(1);
            int won = 0;
            for (int k = 0; k < 1000; k++) {
                float[] s = l.solution, p = new float[s.length];
                double sc = 1 + 0.05 * r.nextGaussian(), a = 0.04 * r.nextGaussian(), ox = 14 * r.nextGaussian(), oy = 14 * r.nextGaussian();
                for (int i = 0; i < s.length; i += 2) {
                    double x = s[i] - s[0], y = s[i + 1] - s[1];
                    p[i] = (float) (s[0] + ox + sc * (x * Math.cos(a) - y * Math.sin(a)) + 3 * r.nextGaussian());
                    p[i + 1] = (float) (s[1] + oy + sc * (x * Math.sin(a) + y * Math.cos(a)) + 3 * r.nextGaussian());
                }
                if (play(l, new Log(), 0.05f, 16, p).state == Sim.State.WON) won++;
            }
            System.out.println(l.name + ": ipucunu titrek elle izleme başarısı %" + won / 10);
            assertTrue(l.name + " " + won, won > (l.holes.length > 0 && l.holes[0].length > 3 ? 700 : 750));
        }
    }

    @Test public void ilkOnBolumdeEngelYok() {
        assertEquals(21, Levels.ALL.length);
        for (int i = 10; i < 21; i++)
            for (float[] h : Levels.ALL[i].holes) assertEquals("çekim 17. bölümde başlar", i >= 16, h.length > 3);
        for (int i = 0; i < 10; i++) assertEquals(0, Levels.ALL[i].holes.length);
        assertTrue(Levels.ALL[10].holes.length > 0);
    }

    /** Rastgele çizimlerin başarı oranı bölümden bölüme belirgin biçimde artmamalı: oyun yavaş yavaş zorlaşır. */
    @Test public void zorlukYavasYavasArtar() {
        double previous = 101;
        for (int i = 0; i < Levels.ALL.length; i++) {
            Random r = new Random(9);
            int won = 0, n = 15000;
            for (int k = 0; k < n; k++) {
                float x = r.nextFloat() * 1000, y = 900 + r.nextFloat() * 1080, len = 80 + 500 * r.nextFloat();
                double a = -Math.PI * r.nextDouble();
                if (play(Levels.ALL[i], new Log(), 0.05f, 16, x, y, x + (float) Math.cos(a) * len, y + (float) Math.sin(a) * len).state == Sim.State.WON) won++;
            }
            double rate = 100.0 * won / n;
            System.out.printf("%2d. %s: rastgele çizgi başarısı %%%.1f%n", i + 1, Levels.ALL[i].name, rate);
            if (i < 10) assertTrue(rate < previous + 1.5);
            if (i == 9) assertTrue(rate > 3);
            assertTrue(Levels.ALL[i].name + " aşırı zor olmamalı", rate > 0.8);
            previous = rate;
        }
    }

    @Test public void yildizaDeginceFirlar() {
        Log log = new Log();
        Sim s = new Sim(level(new float[][] {{500, 600, 80}}, new float[][] {}), log);
        s.begin(100, 1950, 0);
        s.drag(900, 1950, 100);
        s.drag(100, 1700, 200);
        s.drag(500, 1000, 300);
        assertEquals("yıldıza varmadan uzun uzun çizilebilir", Sim.State.DRAWING, s.state);
        assertTrue(s.strokeSteps() * Sim.STEP > 2300);
        s = new Sim(s.level, log);
        s.begin(500, 1500, 0);
        s.drag(500, 690, 100);
        assertEquals("değmeden fırlamaz", Sim.State.DRAWING, s.state);
        s.drag(500, 660, 120);
        assertEquals("değdiği an fırlar ve yıldız uyanır", Sim.State.WON, s.state);
    }

    /** Her bölümde yıldızların altında rahat bir çizim alanı kalmalı. */
    @Test public void cizimAlaniGenis() {
        for (Level l : Levels.ALL)
            for (float[] s : l.stars) assertTrue(l.name, Sim.H - s[1] - s[2] > 850);
    }

    @Test public void cekimYoluBuker() {
        float[][] star = {{100, 100, 10}};
        float[] p = {500, 1600, 500, 1400};
        float straight = 500, x[] = new float[2];
        for (int i = 0; i < 2; i++) x[i] = play(level(star, new float[][] {{700, 800, 50, 300}}), new Log(), i == 0 ? 0.004f : 0.05f, 16, p).x;
        assertTrue("sağdaki delik sağa çekmeli: " + x[0], x[0] > straight + 30);
        assertEquals("kare hızı yolu değiştirmemeli", x[0], x[1], 0.001f);
        assertEquals(straight, play(level(star, new float[][] {{700, 800, 50}}), new Log(), 0.016f, 16, p).x, 0.01f);
    }

    @Test public void nesnelerAlandaVeCakismaz() {
        for (Level l : Levels.ALL) {
            java.util.List<float[]> all = new java.util.ArrayList<>(java.util.Arrays.asList(l.stars));
            all.addAll(java.util.Arrays.asList(l.holes));
            for (int i = 0; i < all.size(); i++) {
                float[] a = all.get(i);
                assertTrue(a[0] - a[2] >= 0 && a[0] + a[2] <= Sim.W && a[1] - a[2] >= 100 && a[1] + a[2] <= 1250);
                for (int j = 0; j < i; j++) {
                    float[] b = all.get(j);
                    assertTrue(l.name, Math.hypot(a[0] - b[0], a[1] - b[1]) > a[2] + b[2] + 20);
                }
            }
        }
    }

    @Test public void duvardanSeker() {
        Log log = new Log();
        assertEquals(Sim.State.WON, play(level(new float[][] {{700, 800, 40}}, new float[][] {}), log, 0.016f, 16, 700, 1400, 800, 1300).state);
        assertEquals("önce sağ, kazandıktan sonra uçarken sol duvar", 2, log.bounces);
    }

    @Test public void karaDelikYutar() {
        Log log = new Log();
        Sim s = play(level(new float[][] {{500, 300, 50}}, new float[][] {{500, 800, 40}}), log, 0.016f, 16, 500, 1500, 500, 1300);
        assertEquals(Sim.State.LOST, s.state);
        assertEquals(0, log.hole);
    }

    @Test public void kapaliDonguSonsuzaKadarSurmez() {
        Log log = new Log();
        play(level(new float[][] {{500, 300, 50}}, new float[][] {}), log, 0.05f, 16, 400, 1400, 600, 1400, 600, 1200, 400, 1200, 400, 1400);
        assertEquals(-1, log.hole);
        assertEquals(1, log.losses);
    }

    @Test public void dokunusVeUzunCizim() {
        Log log = new Log();
        Level l = level(new float[][] {{500, 200, 50}}, new float[][] {});
        assertEquals("kısa dokunuş deneme sayılmaz", Sim.State.READY, play(l, log, 0.05f, 16, 500, 1500, 505, 1490).state);
        assertEquals(0, log.launches);
        Sim s = new Sim(l, log);
        assertFalse("yıldız üstünden başlanamaz", s.begin(500, 200, 0));
        assertTrue(s.begin(100, 1600, 0));
        for (int i = 0; i < 50; i++) s.drag(i % 2 == 0 ? 900 : 100, 1600, i);
        assertEquals("çok uzun çizim kendiliğinden kalkar", Sim.State.FLYING, s.state);
        assertEquals(Sim.MAX_STEPS, s.strokeSteps());
    }
}
