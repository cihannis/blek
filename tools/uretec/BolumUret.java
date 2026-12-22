package com.kivrim.oyun;

import java.io.PrintWriter;
import java.util.*;
import java.util.stream.*;

/**
 * Bölüm tasarım aracı. Her bölüm bir fikirden (düz sekme, dalga, yay, zikzak, halka, kanca) yola çıkar:
 *  1. Fikre uyan bir çizim seçilir; yıldızlar onun izlediği yola, eşit aralıklı bir desenle konur.
 *  2. Binlerce rastgele çizim denenir. Kara delikler, kazanan kestirme çizimlerin en çoğunu kesen
 *     yerlere konur; yani her delik bir kolay çözümü kapatır, süs değildir.
 *  3. Zorluk (rastgele çizimlerin başarı oranı) hedefe uymalı, düz çizgi işe yaramamalı,
 *     çözüm ise titrek elle de çizilebilmelidir.
 *
 * Kullanım: java BolumUret cikti.txt [bölüm başına saniye] [yalnızca şu bölümler: 3,4,7]   -> Levels.java'ya konacak satırlar
 */
public final class BolumUret {
    static final int LINE = 0, WAVE = 1, ARC = 2, ZIGZAG = 3, LOOP = 4, HOOK = 5;
    /** 2..30. bölümlerin fikirleri. */
    static final int[] IDEA = {LINE, ARC, LINE, WAVE, ZIGZAG, LOOP, ARC, HOOK, WAVE,
        LINE, WAVE, ARC, ZIGZAG, LOOP, HOOK, WAVE, LINE, LOOP, ZIGZAG,
        LINE, ARC, WAVE, HOOK, LOOP, ZIGZAG, ARC, WAVE, LOOP, HOOK};
    static final Sim.Listener NONE = new Sim.Listener() {
        public void onLaunch() {} public void onStar(int i, int n) {} public void onBounce(float x, float y) {}
        public void onWin() {} public void onLost(int h) {}
    };

    static double target(int n) {
        if (n <= 10) return 14 * Math.pow(4.5 / 14, (n - 2) / 8.0);
        if (n <= 20) return 3.0 * Math.pow(1.0 / 3.0, (n - 11) / 9.0);
        return 1.3 * Math.pow(0.4 / 1.3, (n - 21) / 9.0);
    }

    static Level level(float[][] stars, float[][] holes, float[] solution) { return new Level("", "", stars, holes, solution); }

    /** @param path verilirse kazanana ya da durana kadar geçilen noktalar eklenir */
    static Sim fly(Level l, float[] p, List<float[]> path) {
        Sim s = new Sim(l, NONE);
        if (!s.begin(p[0], p[1], 0)) return s;
        for (int i = 2; i < p.length; i += 2) s.drag(p[i], p[i + 1], i * 8L);
        s.end();
        if (path != null && s.trailLen > 0)
            for (int k = 0; k < s.trailLen; k += 3) path.add(new float[] {s.tx[(s.trailStart + k) % Sim.TRAIL], s.ty[(s.trailStart + k) % Sim.TRAIL]});
        while (s.moving && s.state != Sim.State.WON) {
            s.advance();
            if (path != null) path.add(new float[] {s.x, s.y});
        }
        return s;
    }

    static boolean wins(Level l, float[] p) { return fly(l, p, null).state == Sim.State.WON; }

    /** Bir fikre uyan çizim. (x, y) başlangıç, a yön, len net boy, q genlik, side taraf, ph evre. */
    static float[] shape(int idea, double x, double y, double a, double len, double q, double side, double ph) {
        int n = idea == LINE ? 1 : idea == ZIGZAG ? 3 : 20;
        float[] p = new float[2 * n + 2];
        for (int i = 0; i <= n; i++) {
            double u = i / (double) n, along = len * u, off = 0;
            switch (idea) {
                case WAVE: off = q * (Math.sin(ph + 6.2832 * u) - Math.sin(ph)); break;
                case ARC: off = q * Math.sin(Math.PI * u); break;
                case ZIGZAG: off = i == 1 ? q : i == 2 ? -q : 0; along = len * (i == 1 ? 0.25 : i == 2 ? 0.75 : u); break;
                case LOOP: off = q * (Math.sin(ph + 6.2832 * u) - Math.sin(ph)); along += q * (Math.cos(ph + 6.2832 * u) - Math.cos(ph)); break;
                case HOOK: off = q * Math.sin(Math.PI * u * u * 1.5); along = len * Math.sin(u * 2.1) * 1.05; break;
                default:
            }
            p[2 * i] = Math.round(x + along * Math.cos(a) - side * off * Math.sin(a));
            p[2 * i + 1] = Math.round(y + along * Math.sin(a) + side * off * Math.cos(a));
        }
        return p;
    }

    static float[] random(Random r, int idea) {
        return shape(idea, r.nextDouble() * 1000, 900 + r.nextDouble() * 1080, -Math.PI * r.nextDouble(), 80 + 480 * r.nextDouble(),
                20 + 200 * r.nextDouble(), r.nextBoolean() ? 1 : -1, 6.2832 * r.nextDouble());
    }

    static final int POOL = 24000;
    static final float[][] TRIES = new float[POOL][];
    static { Random r = new Random(77); for (int i = 0; i < POOL; i++) TRIES[i] = random(r, i % 6); }

    /** @return yüzde olarak başarı; only >= 0 ise yalnızca o türdeki çizimler */
    static double rate(Level l, int n, int only) {
        int won = 0, all = 0;
        for (int i = 0; i < n; i++) {
            if (only >= 0 && i % 6 != only) continue;
            all++;
            if (wins(l, TRIES[i])) won++;
        }
        return 100.0 * won / all;
    }

    static double follow(Level l, int n, double size, double turn, double move, Random r) {
        float[] s = l.solution;
        int won = 0;
        for (int k = 0; k < n; k++) {
            float[] p = new float[s.length];
            double sc = 1 + size * r.nextGaussian(), a = turn * r.nextGaussian(), ox = move * r.nextGaussian(), oy = move * r.nextGaussian();
            for (int i = 0; i < s.length; i += 2) {
                double x = s[i] - s[0], y = s[i + 1] - s[1];
                p[i] = (float) (s[0] + ox + sc * (x * Math.cos(a) - y * Math.sin(a)));
                p[i + 1] = (float) (s[1] + oy + sc * (x * Math.sin(a) + y * Math.cos(a)));
            }
            if (wins(l, p)) won++;
        }
        return 100.0 * won / n;
    }

    static boolean fits(float[] p) {
        for (int i = 0; i < p.length; i += 2) if (p[i] < 50 || p[i] > 950 || p[i + 1] < 1180 || p[i + 1] > 1930) return false;
        return true;
    }

    static boolean room(List<float[]> taken, double x, double y, double r, double gap) {
        for (float[] t : taken) if (Math.hypot(t[0] - x, t[1] - y) < t[2] + r + gap) return false;
        return true;
    }

    static Level candidate(int n, Random r) {
        int idea = IDEA[n - 2];
        float[] stroke = null;
        for (int t = 0; t < 40 && (stroke == null || !fits(stroke)); t++) {
            double len = 170 + 280 * r.nextDouble();
            // Halka kendi üstünden geçecek kadar geniş olmalı.
            double q = idea == LOOP ? len * (0.25 + 0.2 * r.nextDouble()) : 50 + 130 * r.nextDouble();
            stroke = shape(idea, 80 + 840 * r.nextDouble(), 1300 + 600 * r.nextDouble(), -Math.PI * (0.06 + 0.88 * r.nextDouble()), len,
                    q, r.nextBoolean() ? 1 : -1, Math.PI / 2 * r.nextInt(4));
        }
        if (!fits(stroke)) return null;
        List<float[]> taken = new ArrayList<>(), holes = new ArrayList<>(), stars = new ArrayList<>();
        // Çekim (21. bölümden sonra): yolu bükecek kadar yakın, yutmayacak kadar uzak
        int pulls = n <= 20 ? 0 : 1 + (n > 25 ? r.nextInt(2) : 0);
        for (int i = 0; i < pulls; i++) {
            float x = 5 * (24 + r.nextInt(153)), y = 5 * (52 + r.nextInt(140));
            if (!room(taken, x, y, 60, 260)) return null;
            float[] h = {x, y, 58, 260 + 10 * r.nextInt(9)};
            holes.add(h);
            taken.add(h);
        }
        List<float[]> path = new ArrayList<>();
        float[][] hs = holes.toArray(new float[0][]);
        Sim s = fly(level(new float[][] {{-9999, -9999, 1}}, hs, stroke), stroke, path);
        if (s.state == Sim.State.LOST && s.y > 0 && s.y < Sim.H) return null;
        for (float[] h : hs) {
            double near = 9999;
            for (float[] p : path) near = Math.min(near, Math.hypot(p[0] - h[0], p[1] - h[1]));
            if (near < h[2] + 34 || near > h[3] * 0.72) return null;
        }
        // Yıldızlar: yol üzerinde eşit aralıklı desen. Aralık yarım ya da tam çizim boyuysa desen kendini tekrarlar.
        int steps = s.strokeSteps(), from = path.size(), count = Math.min(6, n <= 4 ? 2 + r.nextInt(2) : n <= 10 ? 4 + r.nextInt(2) : 3 + r.nextInt(n < 12 ? 2 : n < 20 ? 3 : 4));
        float rad = Math.round(n <= 10 ? 84 - n : 86 - 0.7f * n);
        double[] gaps = {0.5, 1, 1.5, 0.75, 1.25, 2};
        double gap = steps * gaps[r.nextInt(gaps.length)];
        for (double k = steps / 3 + r.nextInt(steps); k < from && stars.size() < count; k += gap) {
            float[] p = path.get((int) k);
            float x = 5 * Math.round(p[0] / 5), y = 5 * Math.round(p[1] / 5);
            boolean in = x > rad + 12 && x < 988 - rad && y > rad + 110 && y < 1010;
            if (in && room(taken, x, y, rad, 34)) {
                stars.add(new float[] {x, y, rad});
                taken.add(new float[] {x, y, rad});
            } else if (!stars.isEmpty() && in) return null; // desen bozulmasın
        }
        if (stars.size() < count) return null;
        float lo = 9999, hi = 0;
        for (float[] q : stars) { lo = Math.min(lo, q[1]); hi = Math.max(hi, q[1]); }
        if (hi - lo < 300 && n > 3) return null;
        float[][] st = stars.toArray(new float[0][]);
        Level l = level(st, hs, stroke);
        path.clear();
        if (fly(l, stroke, path).state != Sim.State.WON) return null;
        double goal = target(n);
        if (n <= 10) return l;
        double quick = rate(l, 900, -1);
        if (quick < goal || quick > goal * 10) return null;

        // Kara delikler: her biri, kalan kazanan çizimlerin en çoğunu kesen yere
        int plugs = n <= 12 ? 1 : n <= 15 ? 2 : n <= 20 ? 2 + r.nextInt(3) : 1 + r.nextInt(3);
        List<List<float[]>> winners = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            List<float[]> w = new ArrayList<>();
            if (fly(l, TRIES[i], w).state == Sim.State.WON) winners.add(w);
        }
        double first = winners.size() / 50.0;
        if (first < goal * 1.25 || first > goal * 9) return null;
        for (int k = 0; k < plugs; k++) {
            float[] best = null;
            int cut = 0;
            for (int t = 0; t < 150; t++) {
                float[] h = {10 * (9 + r.nextInt(83)), 10 * (20 + r.nextInt(96)), 50 + 4 * r.nextInt(3)};
                if (!room(taken, h[0], h[1], h[2], 24)) continue;
                double near = 9999;
                for (float[] p : path) near = Math.min(near, Math.hypot(p[0] - h[0], p[1] - h[1]));
                if (near < h[2] + 32) continue;
                int c = 0;
                for (List<float[]> w : winners) if (hits(w, h)) c++;
                if (c > cut) { cut = c; best = h; }
            }
            // Kolay çözümlerin en az altıda birini kapatmayan delik gereksizdir.
            if (best == null || cut * 6 < winners.size()) return null;
            holes.add(best);
            taken.add(best);
            float[] b = best;
            winners.removeIf(w -> hits(w, b));
        }
        return level(st, holes.toArray(new float[0][]), stroke);
    }

    static boolean hits(List<float[]> path, float[] h) {
        for (float[] p : path) if ((p[0] - h[0]) * (p[0] - h[0]) + (p[1] - h[1]) * (p[1] - h[1]) < h[2] * h[2]) return true;
        return false;
    }

    static String note(int n, Level l) {
        return String.format(Locale.US, "%2d fikir %d hedef %.2f oran %.2f düz %.2f tolerans %.0f yıldız %d delik %d", n, IDEA[n - 2], target(n),
                rate(l, POOL, -1), rate(l, POOL, LINE), follow(l, 600, 0.05, 0.04, 14, new Random(5)), l.stars.length, l.holes.length);
    }

    static Level find(int n, double seconds) {
        Random r = new Random(900 + n);
        double goal = target(n), bestScore = 9;
        Level best = null;
        long start = System.nanoTime();
        while (best == null || (System.nanoTime() - start) / 1e9 < seconds) {
            // Uygun bölüm çıkmadıkça şartlar yavaş yavaş gevşer (1 -> 3).
            double loose = 1 + Math.min(2, (System.nanoTime() - start) / 1e9 / seconds / 2);
            Level l = candidate(n, r);
            if (l == null || !wins(l, l.solution)) continue;
            double q = rate(l, 3000, -1);
            if (q < goal * 0.4 || q > goal * 2.2) continue;
            // Düz çizgi bölümü değilse düz çizgi işe yaramamalı.
            if (IDEA[n - 2] != LINE && rate(l, 9000, LINE) > loose * (n <= 4 ? goal * 0.7 : n <= 10 ? 2.9 : goal * 0.35)) continue;
            if (follow(l, 100, 0.004, 0.004, 1.5, r) < 100) continue;
            double tol = follow(l, 300, 0.05, 0.04, 14, r);
            if (tol < 77 - 2 * loose) continue;
            double gap = Math.abs(Math.log(Math.max(rate(l, POOL, -1), 0.02) / goal));
            double score = gap + (100 - tol) / 100 - 0.04 * l.stars.length + 0.4 * rate(l, POOL, LINE) / goal;
            if (gap < 0.45 * loose && score < bestScore) { bestScore = score; best = l; }
        }
        return best;
    }

    static String row(float[] v) {
        return IntStream.range(0, v.length).mapToObj(i -> String.valueOf(Math.round(v[i]))).collect(Collectors.joining(", "));
    }

    static String rows(float[][] v) { return Arrays.stream(v).map(q -> "{" + row(q) + "}").collect(Collectors.joining(", ")); }

    public static void main(String[] a) throws Exception {
        double seconds = a.length > 1 ? Double.parseDouble(a[1]) : 20;
        List<Integer> order = IntStream.rangeClosed(2, 30).boxed().collect(Collectors.toList());
        if (a.length > 2) order = Arrays.stream(a[2].split(",")).map(Integer::valueOf).collect(Collectors.toList());
        Collections.shuffle(order, new Random(4));
        Map<Integer, String> out = new java.util.concurrent.ConcurrentSkipListMap<>();
        Object lock = new Object();
        order.stream().map(n -> java.util.concurrent.ForkJoinPool.commonPool().submit(() -> {
            Level l = find(n, seconds);
            out.put(n, "            new float[][] {" + rows(l.stars) + "},\n            new float[][] {" + rows(l.holes) + "},\n            new float[] {" + row(l.solution) + "}),");
            System.out.println(note(n, l));
            synchronized (lock) {
                try (PrintWriter w = new PrintWriter(a[0], "UTF-8")) { for (int k : out.keySet()) w.println("// " + k + "\n" + out.get(k)); }
                catch (java.io.IOException e) { throw new RuntimeException(e); }
            }
        })).collect(Collectors.toList()).forEach(java.util.concurrent.ForkJoinTask::join);
    }
}
