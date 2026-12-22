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
            assertTrue(l.name + " " + won, won > 660);
        }
    }

    @Test public void engellerSiraylaGelir() {
        assertEquals(30, Levels.ALL.length);
        for (int i = 0; i < 30; i++) {
            float[][] holes = Levels.ALL[i].holes;
            assertEquals("kara delikler 11. bölümde başlar", i >= 10, holes.length > 0);
            boolean pull = false;
            for (float[] h : holes) pull |= h.length > 3;
            assertEquals("çekim 21. bölümde başlar", i >= 20, pull);
        }
    }

    /** Düz (kind 0), dalgalı (1) ya da halkalı (2) rastgele çizimlerin yüzde başarısı. */
    private static double luck(Level l, int kind, int n) {
        Random r = new Random(9);
        int won = 0;
        for (int k = 0; k < n; k++) {
            double x = r.nextDouble() * 1000, y = 900 + r.nextDouble() * 1080, len = 80 + 480 * r.nextDouble(), a = -Math.PI * r.nextDouble();
            double q = kind == 0 ? 0 : 20 + 200 * r.nextDouble(), ph = 6.283 * r.nextDouble();
            float[] p = new float[34];
            for (int i = 0; i <= 16; i++) {
                double u = i / 16.0, off = q * (Math.sin(ph + 6.283 * u) - Math.sin(ph)), al = len * u + (kind == 2 ? q * (Math.cos(ph + 6.283 * u) - Math.cos(ph)) : 0);
                p[2 * i] = (float) (x + al * Math.cos(a) - off * Math.sin(a));
                p[2 * i + 1] = (float) (y + al * Math.sin(a) + off * Math.cos(a));
            }
            if (play(l, new Log(), 0.05f, 16, p).state == Sim.State.WON) won++;
        }
        return 100.0 * won / n;
    }

    /** Şansla geçme oranı onar bölümlük dilimlerde belirgin biçimde düşmeli, sonda da imkânsız olmamalı. */
    @Test public void zorlukArtar() {
        double[] part = new double[6];
        for (int i = 0; i < 30; i++) {
            Level l = Levels.ALL[i];
            double line = luck(l, 0, 5000), all = (line + luck(l, 1, 5000) + luck(l, 2, 5000)) / 3;
            System.out.printf("%2d. %s: düz %%%.1f, karışık %%%.2f%n", i + 1, l.name, line, all);
            assertTrue(l.name + " şansla da olsa geçilebilmeli", all > 0.08);
            part[i / 5] += all / 5;
        }
        for (int k = 1; k < 6; k++) assertTrue(java.util.Arrays.toString(part), part[k] < part[k - 1]);
        assertTrue(part[5] < 1);
    }

    /** Kara delikler süs değildir: kaldırılınca bölüm belirgin biçimde kolaylaşır. */
    @Test public void karaDeliklerIseYarar() {
        for (int i = 10; i < 20; i++) {
            Level l = Levels.ALL[i];
            double with = 0, without = 0;
            for (int kind = 0; kind < 3; kind++) {
                with += luck(l, kind, 5000);
                without += luck(level(l.stars, new float[][] {}), kind, 5000);
            }
            assertTrue(l.name + " " + with + " / " + without, without > with * 1.15);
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
