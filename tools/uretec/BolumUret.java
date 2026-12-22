package com.kivrim.oyun;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/**
 * 400 bölümü üretir. Her aday, bir örnek çizimin gerçekten izlediği yolun üstüne yıldız konarak kurulur
 * (yani çözümü baştan vardır), sonra iki ölçümle elenir:
 *   oran     rastgele çizimlerin yüzde kaçı bölümü geçiyor (zorluk; etap içinde hedef eğri boyunca düşer)
 *   tolerans örnek çizimi titrek elle izleyenlerin yüzde kaçı geçiyor (adil olsun diye yüksek tutulur)
 *
 * Kullanım: java BolumUret elle.txt cikti.txt [bölüm başına en çok saniye]
 * Bir bölümü değiştirmeden tutmak için satırını, başına "sıra|" ekleyerek ilk dosyaya koy.
 */
public final class BolumUret {
    static final double[] FIRST = {9, 14, 13, 12, 11, 10, 9, 8}, LAST = {4.5, 4.2, 3.7, 3.2, 2.8, 2.4, 2.0, 1.6};
    static final int WIND = 1, MOON = 2, MOVE = 3, GRAV = 4, BAR = 5, PORTAL = 6, WANDER = 7;
    static final Sim.Listener NONE = new Sim.Listener() {
        public void onLaunch() {} public void onStar(int i, int n) {} public void onBounce(double x, double y, boolean w) {}
        public void onPortal(double x, double y) {} public void onWin() {} public void onLost(int h) {}
    };

    static double target(int stage, int i) { return FIRST[stage] * Math.pow(LAST[stage] / FIRST[stage], i / 49.0); }

    static Sim fly(Level l, double[] p) {
        Sim s = new Sim(l, NONE);
        if (!s.begin(p[0], p[1], 0)) return s;
        for (int i = 2; i < p.length; i += 2) s.drag(p[i], p[i + 1], i * 8L);
        s.end();
        while (s.moving && s.state != Sim.State.WON) s.advance();
        return s;
    }

    static boolean wins(Level l, double[] p) { return fly(l, p).state == Sim.State.WON; }

    /** Düz (amp = 0) ya da tek dalgalı çizim. */
    static double[] wave(double x, double y, double dx, double dy, double amp, double phase, int n) {
        double[] p = new double[2 * n + 2];
        double len = Math.hypot(dx, dy), o = Math.sin(phase);
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n, k = amp * (Math.sin(phase + 2 * Math.PI * u) - o);
            p[2 * i] = x + dx * u - dy / len * k;
            p[2 * i + 1] = y + dy * u + dx / len * k;
        }
        return p;
    }

    static double rate(Level l, int n, Random r) {
        int won = 0;
        for (int k = 0; k < n; k++) {
            double x = r.nextDouble() * 1000, y = 900 + r.nextDouble() * 1080, a = -Math.PI * r.nextDouble(), len = 80 + 500 * r.nextDouble();
            boolean line = k % 2 == 0;
            if (wins(l, wave(x, y, len * Math.cos(a), len * Math.sin(a), line ? 0 : 20 + r.nextDouble() * 230, r.nextDouble() * 6.283, line ? 1 : 24))) won++;
        }
        return 100.0 * won / n;
    }

    static double tolerance(Level l, int n, Random r) {
        double[] s = l.solution;
        int won = 0;
        for (int k = 0; k < n; k++) {
            double[] p = new double[s.length];
            double sc = 1 + 0.05 * r.nextGaussian(), a = 0.04 * r.nextGaussian(), ox = 14 * r.nextGaussian(), oy = 14 * r.nextGaussian();
            for (int i = 0; i < s.length; i += 2) {
                double x = s[i] - s[0], y = s[i + 1] - s[1];
                p[i] = s[0] + ox + sc * (x * Math.cos(a) - y * Math.sin(a));
                p[i + 1] = s[1] + oy + sc * (x * Math.sin(a) + y * Math.cos(a));
            }
            if (wins(l, p)) won++;
        }
        return 100.0 * won / n;
    }

    /** İpucunu özenle izleyen (birkaç birim kayan) her çizim kazanmalı; kıl payı çözümler elenir. */
    static boolean steady(Level l) {
        double[] s = l.solution;
        Random r = new Random(3);
        for (int k = 0; k < 80; k++) {
            double[] p = new double[s.length];
            double sc = 1 + 0.012 * (r.nextDouble() - 0.5), a = 0.012 * (r.nextDouble() - 0.5), ox = 8 * (r.nextDouble() - 0.5), oy = 8 * (r.nextDouble() - 0.5);
            for (int i = 0; i < s.length; i += 2) {
                double x = s[i] - s[0], y = s[i + 1] - s[1];
                p[i] = s[0] + ox + sc * (x * Math.cos(a) - y * Math.sin(a));
                p[i + 1] = s[1] + oy + sc * (x * Math.sin(a) + y * Math.cos(a));
            }
            if (!wins(l, p)) return false;
        }
        return true;
    }

    static double[] stroke(Random r) {
        double x = 80 + r.nextDouble() * 840, y = 1330 + r.nextDouble() * 500, a = -Math.PI * (0.1 + 0.8 * r.nextDouble()), len = 190 + 280 * r.nextDouble();
        double dx = len * Math.cos(a), dy = len * Math.sin(a), side = r.nextBoolean() ? 1 : -1;
        double[] p;
        switch (r.nextInt(4)) {
            case 0: p = new double[] {x, y, x + dx, y + dy}; break;
            case 1: p = wave(x, y, dx * 1.2, dy * 1.2, side * (45 + r.nextDouble() * 110), 0, 20); break;
            case 2: { // yay
                p = new double[26];
                double h = side * (60 + 130 * r.nextDouble());
                for (int i = 0; i < 13; i++) {
                    double u = i / 12.0, k = h * Math.sin(Math.PI * u);
                    p[2 * i] = x + dx * u - dy / len * k;
                    p[2 * i + 1] = y + dy * u + dx / len * k;
                }
                break;
            }
            default: { // halka
                p = new double[42];
                double q = 60 + 60 * r.nextDouble(), ph = r.nextDouble() * 6.283;
                for (int i = 0; i < 21; i++) {
                    double u = i / 20.0;
                    p[2 * i] = x + dx * u + q * (Math.cos(ph + side * 6.283 * u) - Math.cos(ph));
                    p[2 * i + 1] = y + dy * u + q * (Math.sin(ph + side * 6.283 * u) - Math.sin(ph));
                }
            }
        }
        for (int i = 0; i < p.length; i++) {
            p[i] = Math.round(p[i]);
            if (i % 2 == 0 ? p[i] < 40 || p[i] > 960 : p[i] < 1190 || p[i] > 1950) return null;
        }
        return p;
    }

    static double five(double v) { return Math.round(v / 5) * 5; }

    /** Cisimlerin birbirinden uzak durması için kapladıkları daireler. */
    static boolean room(List<double[]> taken, double x, double y, double r, double gap) {
        for (double[] t : taken) if (Math.hypot(t[0] - x, t[1] - y) < t[2] + r + gap) return false;
        return true;
    }

    static Level candidate(int stage, int index, Random r) {
        double f = index / 49.0;
        Level l = new Level();
        l.stage = stage;
        l.solution = stroke(r);
        if (l.solution == null) return null;
        // Hangi unsurlar var?
        Set<Integer> use = new HashSet<>();
        if (stage > 0) use.add(stage);
        if (stage == WANDER) {
            use.add(1 + r.nextInt(6));
            if (f > 0.3) use.add(1 + r.nextInt(6));
        } else if (stage > 1 && f > 0.25 && r.nextDouble() < 0.25 + 0.5 * f) use.add(1 + r.nextInt(stage - 1));
        int holes = stage == 0 ? 1 + r.nextInt(f > 0.5 ? 3 : 2) : r.nextInt(index < 4 ? 1 : f > 0.5 ? 4 : 3);
        List<double[]> taken = new ArrayList<>(), list = new ArrayList<>();
        if (use.contains(PORTAL)) {
            double x1 = five(110 + r.nextInt(780)), y1 = five(700 + r.nextInt(400)), x2 = five(110 + r.nextInt(780)), y2 = five(190 + r.nextInt(700));
            if (Math.hypot(x1 - x2, y1 - y2) < 380) return null;
            l.portals = new double[][] {{x1, y1, x2, y2, 62}};
            taken.add(new double[] {x1, y1, 62});
            taken.add(new double[] {x2, y2, 62});
        }
        if (use.contains(WIND)) {
            int n = 1 + (f > 0.4 && r.nextBoolean() ? 1 : 0);
            for (int i = 0; i < n; i++) {
                double h = five(200 + r.nextInt(220)), y = n == 1 ? five(200 + r.nextInt(600)) : 170 + i * 490 + five(r.nextInt(60));
                boolean full = r.nextInt(3) > 0;
                double w = full ? 1000 : 500, v = (0.9 + 0.2 * r.nextInt(4 + (int) (3 * f))) * (r.nextBoolean() ? 1 : -1);
                list.add(new double[] {full || r.nextBoolean() ? 0 : 500, y, w, h, Math.round(v * 10) / 10.0, 0});
            }
            l.winds = list.toArray(new double[0][]);
            list.clear();
        }
        if (use.contains(MOON)) {
            for (int i = 0, n = 1 + (f > 0.35 ? r.nextInt(2) : 0); i < n; i++) {
                double x = five(130 + r.nextInt(740)), y = five(230 + r.nextInt(780)), rad = 70 + five(r.nextInt(50));
                if (!room(taken, x, y, rad, 80)) return null;
                list.add(new double[] {x, y, rad});
                taken.add(new double[] {x, y, rad});
            }
            l.moons = list.toArray(new double[0][]);
            list.clear();
        }
        if (use.contains(BAR)) {
            for (int i = 0, n = 1 + r.nextInt(f > 0.35 ? 3 : 2); i < n; i++) {
                double x = 200 + r.nextInt(600), y = 230 + r.nextInt(760), a = Math.toRadians(15 * r.nextInt(12)), half = 90 + r.nextInt(80);
                double cx = Math.cos(a), sy = Math.sin(a);
                if (!room(taken, x, y, half, 40)) return null;
                list.add(new double[] {five(x - cx * half), five(y - sy * half), five(x + cx * half), five(y + sy * half)});
                for (int k = -2; k <= 2; k++) taken.add(new double[] {x + cx * half * k / 2, y + sy * half * k / 2, 25});
            }
            l.bars = list.toArray(new double[0][]);
            list.clear();
        }
        int gravity = use.contains(GRAV) ? 1 + (f > 0.4 ? r.nextInt(2) : 0) : 0, wander = use.contains(WANDER) ? 1 + (f > 0.5 ? r.nextInt(2) : 0) : 0;
        holes = Math.max(holes, Math.max(gravity, wander));
        for (int i = 0; i < holes; i++) {
            double x = five(110 + r.nextInt(780)), y = five(220 + r.nextInt(800)), rad = 52 + r.nextInt(3) * 4;
            double[] h = {x, y, rad, i < gravity ? 250 + 10 * r.nextInt(10) : 0, 0, 0, 0};
            if (i < wander) {
                double a = r.nextDouble() * 6.283, m = 150 + r.nextInt(200);
                h[4] = five(m * Math.cos(a));
                h[5] = five(m * Math.sin(a));
                h[6] = 160 + 20 * r.nextInt(8);
                if (x + h[4] < 80 || x + h[4] > 920 || y + h[5] < 180 || y + h[5] > 1050) return null;
            }
            for (int k = 0; k <= 2; k++) if (!room(taken, x + h[4] * k / 2, y + h[5] * k / 2, rad, 70)) return null;
            for (int k = 0; k <= 2; k++) taken.add(new double[] {x + h[4] * k / 2, y + h[5] * k / 2, rad});
            list.add(h);
        }
        l.holes = list.toArray(new double[0][]);
        list.clear();

        // Yıldızsız uçuşun yolu
        Sim s = new Sim(l, NONE);
        l.stars = new double[][] {{-9999, -9999, 1, 0, 0, 0}};
        s = new Sim(l, NONE);
        if (!s.begin(l.solution[0], l.solution[1], 0)) return null;
        for (int i = 2; i < l.solution.length; i += 2) s.drag(l.solution[i], l.solution[i + 1], i * 8L);
        s.end();
        List<double[]> path = new ArrayList<>();
        int need = stage == WIND ? Sim.WIND : stage == MOON ? Sim.MOON : stage == GRAV ? Sim.GRAVITY : stage == BAR ? Sim.BAR : stage == PORTAL ? Sim.PORTAL : 0, met = -1;
        double closest = 9999;
        while (s.moving && path.size() < 900) {
            s.advance();
            path.add(new double[] {s.x, s.y});
            if (met < 0 && (s.touched & need) == need) met = path.size();
            for (int i = 0; i < l.holes.length; i++) closest = Math.min(closest, Math.hypot(s.x - s.holeX(i), s.y - s.holeY(i)) - l.holes[i][2]);
        }
        if (met < 0 || s.moving || s.state == Sim.State.LOST && s.y > 0 && s.y < Sim.H || path.size() < 130) return null;
        if (l.holes.length > 0 && (closest < 34 || closest > 190)) return null;

        // Yolun üstüne yıldızlar
        int count = Math.min(6, 2 + (int) (f * 2.4 + stage * 0.12 + r.nextDouble() * 1.1));
        double rad = Math.round(90 - 14 * f - stage * 0.6);
        int movers = use.contains(MOVE) ? 1 + (int) (f * 1.6 + r.nextDouble()) : 0;
        boolean after = false;
        for (int t = 0; t < 160 && list.size() < count; t++) {
            int k = 4 + r.nextInt(path.size() - 4);
            double[] q = path.get(k), st = {q[0], q[1], rad, 0, 0, 0};
            if (list.size() < movers) {
                double m = 140 + r.nextInt(170), a = r.nextInt(3) > 0 ? (r.nextBoolean() ? 0 : Math.PI) : r.nextDouble() * 6.283;
                st[3] = five(m * Math.cos(a));
                st[4] = five(m * Math.sin(a));
                st[5] = 140 + 20 * r.nextInt(8);
                st[0] -= st[3] * Level.sway(st[5], k + 1);
                st[1] -= st[4] * Level.sway(st[5], k + 1);
            }
            st[0] = five(st[0]);
            st[1] = five(st[1]);
            boolean ok = true;
            for (int e = 0; e <= 2; e++) {
                double x = st[0] + st[3] * e / 2, y = st[1] + st[4] * e / 2;
                if (x < rad + 12 || x > 988 - rad || y < rad + 110 || y > 1040 || !room(taken, x, y, rad, 34)) ok = false;
            }
            if (!ok) continue;
            for (int e = 0; e <= 2; e++) taken.add(new double[] {st[0] + st[3] * e / 2, st[1] + st[4] * e / 2, rad});
            list.add(st);
            if (k >= met) after = true;
        }
        if (list.size() < count || !after) return null;
        double lo = 9999, hi = 0;
        for (double[] q : list) { lo = Math.min(lo, q[1]); hi = Math.max(hi, q[1]); }
        if (hi - lo < (count > 2 ? 420 : 260)) return null;
        list.sort((p, q) -> Double.compare(q[1], p[1]));
        l.stars = list.toArray(new double[0][]);
        return wins(l, l.solution) ? l : null;
    }

    static Level find(int stage, int index, double seconds) {
        Random r = new Random(1000L * stage + index);
        double goal = target(stage, index), bestGap = 9;
        Level best = null;
        long start = System.nanoTime();
        while (true) {
            double spent = (System.nanoTime() - start) / 1e9;
            if (spent > seconds && best != null) return best;
            Level l = candidate(stage, index, r);
            if (l == null) continue;
            double quick = rate(l, 700, r);
            if (Math.abs(Math.log(Math.max(quick, 0.1) / goal)) > 0.6) continue;
            if (!steady(l) || tolerance(l, 250, r) < 82) continue;
            double exact = rate(l, 5000, r), gap = Math.abs(Math.log(Math.max(exact, 0.1) / goal));
            if (gap < bestGap) {
                bestGap = gap;
                best = l;
            }
            if (bestGap < 0.10) return best;
        }
    }

    static String join(double[][] items, int keep) {
        return Arrays.stream(items).map(q -> {
            int n = q.length;
            while (n > keep && q[n - 1] == 0) n--;
            return Arrays.stream(q, 0, n).mapToObj(BolumUret::num).collect(Collectors.joining(","));
        }).collect(Collectors.joining(";"));
    }

    static String num(double v) { return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); }

    static String format(Level l) {
        return l.stage + "|" + join(l.stars, 3) + "|" + join(l.holes, 3) + "|" + join(l.winds, 6) + "|" + join(l.moons, 3) + "|" + join(l.bars, 4) + "|"
                + join(l.portals, 5) + "|" + Arrays.stream(l.solution).mapToObj(BolumUret::num).collect(Collectors.joining(",")) + "|" + l.tip;
    }

    /** Elle hazırlanmış bölümler "sıra|" ile başlar ve yerlerini korur. */
    public static void main(String[] args) throws Exception {
        Level[][] all = new Level[8][50];
        for (String line : Files.readAllLines(Paths.get(args[0]), StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            int bar = line.indexOf('|');
            Level l = Levels.parse(line.substring(bar + 1));
            all[l.stage][Integer.parseInt(line.substring(0, bar)) - 1] = l;
        }
        double seconds = args.length > 2 ? Double.parseDouble(args[2]) : 20;
        AtomicInteger done = new AtomicInteger();
        List<int[]> todo = new ArrayList<>();
        for (int s = 0; s < 8; s++) for (int i = 0; i < 50; i++) if (all[s][i] == null) todo.add(new int[] {s, i});
        Collections.shuffle(todo, new Random(1));
        todo.parallelStream().forEach(q -> {
            all[q[0]][q[1]] = find(q[0], q[1], seconds);
            int n = done.incrementAndGet();
            if (n % 20 == 0) System.err.println(n + "/" + todo.size());
        });
        String[][] tips = {{"0,16,Kara deliklere dikkat"},
            {"1,0,Rüzgâr ışığı yana sürükler"}, {"2,0,Ay ışığı yansıtır"}, {"3,0,Bu yıldız, ışık uçarken hareket eder"},
            {"4,0,Mor halkalar ışığı kendine çeker"}, {"5,0,Buz halkaları ışığı sektirir"}, {"6,0,Solucan deliği ışığı öbür ucuna taşır"}, {"7,0,Kara delik ışıkla birlikte harekete geçer"}};
        for (String[] t : tips) {
            String[] q = t[0].split(",", 3);
            all[Integer.parseInt(q[0])][Integer.parseInt(q[1])].tip = q[2];
        }
        try (PrintWriter w = new PrintWriter(args[1], "UTF-8")) {
            w.println("# etap|yıldızlar|delikler|rüzgârlar|aylar|çubuklar|solucan delikleri|örnek çizim|ipucu yazısı");
            for (Level[] stage : all) for (Level l : stage) w.println(format(l));
        }
    }
}
