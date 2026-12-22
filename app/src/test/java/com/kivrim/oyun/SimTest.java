package com.kivrim.oyun;

import static org.junit.Assert.*;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.Test;

/** Oyun kurallarının ve bölümlerin testleri. */
public class SimTest {
    private static class Log implements Sim.Listener {
        int launches, bounces, walls, portals, wins, losses, hole = -2;
        public void onLaunch() { launches++; }
        public void onStar(int i, int n) { }
        public void onBounce(double x, double y, boolean wall) { if (wall) walls++; else bounces++; }
        public void onPortal(double x, double y) { portals++; }
        public void onWin() { wins++; }
        public void onLost(int t) { losses++; hole = t; }
    }

    static final Level[][] ALL = load();

    static Level[][] load() {
        File f = new File("src/main/res/raw/bolumler.txt");
        try {
            return Levels.read(new FileInputStream(f.exists() ? f : new File("app/" + f)));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    private static List<Level> all() {
        List<Level> out = new ArrayList<>();
        for (Level[] s : ALL) Collections.addAll(out, s);
        return out;
    }

    private static String name(Level l) { return Levels.STAGES[l.stage] + " " + (l.index + 1); }

    private static Sim play(Level l, Log log, double dt, int ms, double... p) {
        Sim s = new Sim(l, log);
        if (!s.begin(p[0], p[1], 0)) return s;
        for (int i = 2; i < p.length; i += 2) s.drag(p[i], p[i + 1], i * ms);
        s.end();
        for (int i = 0; s.moving && i < 100000; i++) s.update(dt);
        assertFalse("çizgi sonunda durmalı", s.moving);
        return s;
    }

    private static Level level(double[]... stars) {
        Level l = new Level();
        l.stars = new double[stars.length][];
        for (int i = 0; i < stars.length; i++) l.stars[i] = java.util.Arrays.copyOf(stars[i], 6);
        return l;
    }

    private static double[][] hole(double... h) { return new double[][] {java.util.Arrays.copyOf(h, 7)}; }

    private static double[] p(double... v) { return v; }

    @Test public void sekizEtapElliserBolum() {
        assertEquals(8, ALL.length);
        for (Level[] s : ALL) assertEquals(50, s.length);
        for (int i = 0; i < 10; i++) assertEquals("ilk 10 bölümde engel yok", 0, ALL[0][i].holes.length);
        for (int i = 10; i < 50; i++) assertTrue(ALL[0][i].holes.length > 0);
        for (int i = 0; i < 50; i++) {
            assertTrue(ALL[1][i].winds.length > 0);
            assertTrue(ALL[2][i].moons.length > 0);
            assertTrue(ALL[3][i].stars[0][5] > 0 || ALL[3][i].stars[ALL[3][i].stars.length - 1][5] > 0 || moving(ALL[3][i].stars, 5));
            assertTrue(ALL[4][i].holes[0][3] > 0);
            assertTrue(ALL[5][i].bars.length > 0);
            assertTrue(ALL[6][i].portals.length > 0);
            assertTrue(moving(ALL[7][i].holes, 6));
        }
        for (int s = 0; s < 8; s++) assertFalse("yeni unsur anlatılmalı", ALL[s][0].tip.isEmpty());
    }

    private static boolean moving(double[][] items, int period) {
        for (double[] q : items) if (q[period] > 0) return true;
        return false;
    }

    @Test public void ipuclariHerHizdaCozer() {
        for (Level l : all())
            for (double dt : new double[] {0.004, 1 / 60.0, 0.05})
                for (int ms : new int[] {0, 3, 200}) {
                    Log log = new Log();
                    assertEquals(name(l), Sim.State.WON, play(l, log, dt, ms, l.solution).state);
                    assertEquals(1, log.wins);
                    assertEquals(0, log.losses);
                    assertEquals(1, log.launches);
                }
    }

    /** El titremesi, kayma ve boy farkı olsa da ipucunu izleyen oyuncu makul sıklıkta başarmalı. */
    @Test public void ipucuElleCizilebilir() {
        for (Level l : all()) {
            Random r = new Random(1);
            int won = 0;
            for (int k = 0; k < 250; k++) {
                double[] s = l.solution, p = new double[s.length];
                double sc = 1 + 0.05 * r.nextGaussian(), a = 0.04 * r.nextGaussian(), ox = 14 * r.nextGaussian(), oy = 14 * r.nextGaussian();
                for (int i = 0; i < s.length; i += 2) {
                    double x = s[i] - s[0], y = s[i + 1] - s[1];
                    p[i] = s[0] + ox + sc * (x * Math.cos(a) - y * Math.sin(a)) + 3 * r.nextGaussian();
                    p[i + 1] = s[1] + oy + sc * (x * Math.sin(a) + y * Math.cos(a)) + 3 * r.nextGaussian();
                }
                if (play(l, new Log(), 0.05, 16, p).state == Sim.State.WON) won++;
            }
            assertTrue(name(l) + " %" + won / 2.5, won > 160);
        }
    }

    /** Zorluk ölçüsü: rastgele çizimlerin başarı oranı. Etap içinde ve etaptan etaba düşmeli. */
    @Test public void zorlukYavasYavasArtar() {
        double[][] tenth = new double[8][5];
        for (Level l : all()) {
            Random r = new Random(9);
            int won = 0, n = 2000;
            for (int k = 0; k < n; k++) {
                double x = r.nextDouble() * 1000, y = 900 + r.nextDouble() * 1080, len = 80 + 500 * r.nextDouble(), a = -Math.PI * r.nextDouble();
                double amp = k % 2 == 0 ? 0 : 20 + 230 * r.nextDouble(), f = 6.283 * r.nextDouble(), dx = Math.cos(a), dy = Math.sin(a);
                double[] p = new double[34];
                for (int i = 0; i <= 16; i++) {
                    double u = i / 16.0, q = amp * (Math.sin(f + 6.283 * u) - Math.sin(f));
                    p[2 * i] = x + dx * len * u - dy * q;
                    p[2 * i + 1] = y + dy * len * u + dx * q;
                }
                if (play(l, new Log(), 0.05, 16, p).state == Sim.State.WON) won++;
            }
            double rate = 100.0 * won / n;
            assertTrue(name(l) + " aşırı zor: " + rate, rate > 0.5);
            tenth[l.stage][l.index / 10] += rate / 10;
        }
        for (int s = 0; s < 8; s++) {
            System.out.println(Levels.STAGES[s] + " " + java.util.Arrays.toString(tenth[s]));
            for (int k = 1; k < 5; k++) assertTrue(Levels.STAGES[s] + " " + k, tenth[s][k] < tenth[s][k - 1] + 0.8);
            assertTrue(tenth[s][4] < tenth[s][0] * 0.75);
            if (s > 0) assertTrue("etap sonları giderek zorlaşmalı", tenth[s][4] < tenth[s - 1][4] + 0.4);
        }
    }

    @Test public void yildizaDeginceFirlar() {
        Log log = new Log();
        Sim s = new Sim(level(p(500, 600, 80)), log);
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

    @Test public void yerlesimDuzgun() {
        for (Level l : all()) {
            List<double[]> round = new ArrayList<>();
            for (double[] q : l.stars) { round.add(p(q[0], q[1], q[2])); round.add(p(q[0] + q[3], q[1] + q[4], q[2])); }
            for (double[] q : l.holes) { round.add(p(q[0], q[1], q[2])); round.add(p(q[0] + q[4], q[1] + q[5], q[2])); }
            for (double[] q : l.moons) round.add(q);
            for (double[] q : l.portals) { round.add(p(q[0], q[1], q[4])); round.add(p(q[2], q[3], q[4])); }
            for (double[] a : round) {
                assertTrue(name(l) + " yanlardan taşmamalı", a[0] - a[2] >= 0 && a[0] + a[2] <= Sim.W);
                assertTrue(name(l) + " üst yazıya değmemeli", a[1] - a[2] >= 95);
                assertTrue(name(l) + " çizime yer kalmalı", Sim.H - a[1] - a[2] > 780);
                for (double[] b : round) {
                    double d = Math.hypot(a[0] - b[0], a[1] - b[1]);
                    // Aynı cismin iki ucu birbirine yakın olabilir.
                    if (a != b && Math.abs(round.indexOf(a) - round.indexOf(b)) > 1) assertTrue(name(l) + " çakışma " + d, d > a[2] + b[2] + 15);
                }
                for (double[] q : l.bars) assertTrue(name(l), Sim.barDistance(q, a[0], a[1]) > a[2] + 10);
            }
        }
    }

    @Test public void cekimVeRuzgarYoluBuker() {
        double[] up = {500, 1600, 500, 1400}, x = new double[2];
        Level l = level(p(100, 100, 10));
        assertEquals(500, play(l, new Log(), 0.016, 16, up).x, 0.01);
        l.holes = hole(700, 800, 50, 300);
        for (int i = 0; i < 2; i++) x[i] = play(l, new Log(), i == 0 ? 0.004 : 0.05, 16, up).x;
        assertTrue("sağdaki delik sağa çekmeli: " + x[0], x[0] > 530);
        assertEquals("kare hızı yolu değiştirmemeli", x[0], x[1], 0.001);
        l.holes = new double[0][];
        l.winds = new double[][] {{0, 500, 1000, 300, 2, 0}};
        assertEquals("50 adım boyunca 2 birim", 600, play(l, new Log(), 0.016, 16, up).x, 3);
    }

    @Test public void yansitanlar() {
        Level l = level(p(500, 100, 30));
        Log log = new Log();
        l.moons = new double[][] {{500, 700, 80}};
        Sim s = play(l, log, 0.016, 16, 500, 1600, 500, 1400);
        assertEquals(1, log.bounces);
        assertTrue("aya dik çarpan geri döner", s.y > Sim.H);
        l.moons = new double[0][];
        l.bars = new double[][] {{400, 800, 600, 600}};
        log = new Log();
        s = play(l, log, 0.016, 16, 500, 1600, 500, 1400);
        assertTrue(log.bounces > 0);
        assertTrue("45 derecelik çubuk yana saptırır", log.walls > 0);
        Sim d = new Sim(l, log);
        d.begin(500, 1500, 0);
        d.drag(500, 500, 100);
        assertEquals("çizerken buza değince fırlar", Sim.State.FLYING, d.state);
    }

    @Test public void solucanDeligiTasir() {
        Level l = level(p(800, 200, 40));
        l.portals = new double[][] {{300, 900, 800, 500, 60}};
        Log log = new Log();
        assertEquals(Sim.State.WON, play(l, log, 0.016, 16, 300, 1600, 300, 1400).state);
        assertEquals("öbür uçta takılıp kalmamalı", 1, log.portals);
    }

    @Test public void hareketliYildiz() {
        Level l = level(p(200, 600, 60, 400, 0, 100));
        Sim s = new Sim(l, new Log());
        assertEquals(200, s.starX(0), 0);
        s.flown = 50;
        assertEquals(600, s.starX(0), 1e-9);
        s.flown = 100;
        assertEquals(200, s.starX(0), 1e-9);
    }

    @Test public void duvardanSeker() {
        Log log = new Log();
        assertEquals(Sim.State.WON, play(level(p(700, 800, 40)), log, 0.016, 16, 700, 1400, 800, 1300).state);
        assertEquals("önce sağ, kazandıktan sonra uçarken sol duvar", 2, log.walls);
    }

    @Test public void karaDelikYutar() {
        Log log = new Log();
        Level l = level(p(500, 300, 50));
        l.holes = hole(500, 800, 40);
        assertEquals(Sim.State.LOST, play(l, log, 0.016, 16, 500, 1500, 500, 1300).state);
        assertEquals(0, log.hole);
    }

    @Test public void kapaliDonguSonsuzaKadarSurmez() {
        Log log = new Log();
        play(level(p(500, 300, 50)), log, 0.05, 16, 400, 1400, 600, 1400, 600, 1200, 400, 1200, 400, 1400);
        assertEquals(-1, log.hole);
        assertEquals(1, log.losses);
    }

    @Test public void dokunusVeUzunCizim() {
        Log log = new Log();
        Level l = level(p(500, 200, 50));
        assertEquals("kısa dokunuş deneme sayılmaz", Sim.State.READY, play(l, log, 0.05, 16, 500, 1500, 505, 1490).state);
        assertEquals(0, log.launches);
        Sim s = new Sim(l, log);
        assertFalse("yıldız üstünden başlanamaz", s.begin(500, 200, 0));
        assertTrue(s.begin(100, 1600, 0));
        for (int i = 0; i < 50; i++) s.drag(i % 2 == 0 ? 900 : 100, 1600, i);
        assertEquals("çok uzun çizim kendiliğinden kalkar", Sim.State.FLYING, s.state);
        assertEquals(Sim.MAX_STEPS, s.strokeSteps());
    }
}
