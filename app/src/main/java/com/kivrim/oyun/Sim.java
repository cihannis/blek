package com.kivrim.oyun;

/**
 * Oyunun kuralları. Android'e bağımlı değildir, bu yüzden masaüstünde test edilebilir.
 * web/kivrim.html içindeki Sim sınıfı bunun birebir karşılığıdır; ikisi birlikte değişmelidir.
 *
 * Oyuncu bir çizgi çizer; parmağını kaldırınca çizgi aynı hareketi uç uca tekrarlayarak ilerler.
 * Yıldızları uyandırır, kara deliğe değerse yutulur; rüzgâr ve çekim yolunu büker, duvar, ay ve
 * buz çubukları yansıtır, solucan delikleri taşır. İzlenen yol yalnızca çizimin şekline bağlıdır;
 * hız ve kare süresi sonucu değiştirmez.
 */
public final class Sim {
    public static final double W = 1000, H = 2000;
    /** Çizgi bu uzunlukta eşit adımlara bölünür. */
    public static final double STEP = 6;
    /** Yıldıza bu kadar yaklaşmak yeter; oyuncu lehine cömerttir. */
    public static final double STAR_REACH = 26;
    /** Yansıtan cisimlere çizginin merkezi bu kadar yaklaşabilir. */
    static final double SOLID_REACH = 8;
    public static final double BAR_R = 12;
    static final int MIN_STEPS = 10;
    static final int MAX_STEPS = 450;
    /** Çekim alanının merkeze yakın yerde her adımda uyguladığı en büyük kayma. */
    static final double PULL = 2.6;
    /** Yeni yıldız uyandırmadan gidilebilecek en uzun yol (adım). Sonsuz döngüleri bitirir. */
    static final int MAX_IDLE_STEPS = 1000;
    static final double EXIT = 120;
    static final double MIN_SPEED = 750, MAX_SPEED = 1900;

    /** {@link #touched} bitleri: çizginin uçarken etkilendiği unsurlar. */
    static final int WIND = 1, MOON = 2, GRAVITY = 4, BAR = 8, PORTAL = 16, WALL = 32;

    public enum State { READY, DRAWING, FLYING, WON, LOST }

    public interface Listener {
        void onLaunch();
        void onStar(int index, int litCount);
        /** Çizgi (x, y) noktasında bir şeyden sekti. */
        void onBounce(double x, double y, boolean wall);
        void onPortal(double x, double y);
        void onWin();
        /** @param hole yutan kara deliğin sırası, çizgi alandan çıktıysa ya da yorulduysa -1 */
        void onLost(int hole);
    }

    public final Level level;
    public final boolean[] lit;
    public State state = State.READY;
    public int litCount;
    /** Çizginin ucu. */
    public double x, y;
    /** Çizgi artık hareket etmiyorsa false. */
    public boolean moving;
    /** Uçuşun başından beri atılan adım; hareketli cisimlerin konumunu belirler. */
    public int flown;
    int touched;

    /** Ekrana çizilecek iz: son TRAIL nokta, halka tampon. */
    public static final int TRAIL = MAX_STEPS + 10;
    /** Uçarken görünen izin en kısa boyu; uzun çizimlerde bütün çizim görünür. */
    private static final int FLIGHT_TRAIL = 340;
    public final float[] tx = new float[TRAIL], ty = new float[TRAIL];
    /** Bu noktaya solucan deliğinden atlandı; önceki noktayla birleştirilmez. */
    public final boolean[] jump = new boolean[TRAIL];
    public int trailStart, trailLen;

    private final Listener listener;
    private final double[] sx = new double[MAX_STEPS], sy = new double[MAX_STEPS], dur = new double[MAX_STEPS];
    private int steps;
    private long rawT;
    private int cursor, idle;
    private double clock;
    /** Sekmelerin çizime uyguladığı yansıma: [a b; c d]. */
    private double a, b, c, d;
    private boolean inPortal;

    public Sim(Level level, Listener listener) {
        this.level = level;
        this.listener = listener;
        this.lit = new boolean[level.stars.length];
    }

    public int strokeSteps() { return steps; }

    public double starX(int i) { return level.stars[i][0] + level.stars[i][3] * Level.sway(level.stars[i][5], flown); }
    public double starY(int i) { return level.stars[i][1] + level.stars[i][4] * Level.sway(level.stars[i][5], flown); }
    public double holeX(int i) { return level.holes[i][0] + level.holes[i][4] * Level.sway(level.holes[i][6], flown); }
    public double holeY(int i) { return level.holes[i][1] + level.holes[i][5] * Level.sway(level.holes[i][6], flown); }

    public void reset() {
        java.util.Arrays.fill(lit, false);
        litCount = 0;
        steps = 0;
        flown = 0;
        touched = 0;
        trailStart = trailLen = 0;
        moving = false;
        state = State.READY;
    }

    /** Çizime başlar. Nokta bir cismin üstündeyse ya da bölüm bittiyse reddeder. */
    public boolean begin(double px, double py, long timeMs) {
        if (state == State.WON || state == State.DRAWING) return false;
        px = clamp(px, 0, W);
        py = clamp(py, 0, H);
        reset();
        if (blocked(px, py)) return false;
        state = State.DRAWING;
        x = px;
        y = py;
        rawT = timeMs;
        pushTrail(false);
        return true;
    }

    public void drag(double px, double py, long timeMs) {
        if (state != State.DRAWING) return;
        px = clamp(px, 0, W);
        py = clamp(py, 0, H);
        double dist = hypot(px - x, py - y);
        int n = (int) (dist / STEP);
        if (n == 0) return; // Kalan küçük mesafe bir sonraki olayda birikir.
        double ux = (px - x) / dist * STEP, uy = (py - y) / dist * STEP;
        double per = Math.max(0, timeMs - rawT) / 1000.0 / n;
        rawT = timeMs;
        for (int i = 0; i < n; i++) {
            sx[steps] = ux;
            sy[steps] = uy;
            dur[steps] = per;
            steps++;
            x += ux;
            y += uy;
            pushTrail(false);
            // Parmak bir cisme değdiği an ya da çizgi çok uzarsa ışık kendiliğinden yola çıkar.
            if (steps == MAX_STEPS || blocked(x, y)) {
                launch();
                return;
            }
        }
    }

    public void end() {
        if (state != State.DRAWING) return;
        if (steps < MIN_STEPS) reset();
        else launch();
    }

    public void cancel() {
        if (state == State.DRAWING) reset();
    }

    /** Çizerken değilince ışığı fırlatan cisimler (rüzgâr hariç hepsi). */
    private boolean blocked(double px, double py) {
        if (star(px, py, 0) >= 0 || hole(px, py) >= 0 || portal(px, py) >= 0) return true;
        for (double[] m : level.moons) if (hypot(px - m[0], py - m[1]) < m[2] + SOLID_REACH) return true;
        for (double[] q : level.bars) if (barDistance(q, px, py) < BAR_R + SOLID_REACH) return true;
        return false;
    }

    private void launch() {
        normalizeTiming();
        state = State.FLYING;
        moving = true;
        cursor = idle = flown = 0;
        a = d = 1;
        b = c = 0;
        clock = 0;
        inPortal = portal(x, y) >= 0;
        if (inPortal) teleport(portal(x, y));
        listener.onLaunch();
        collide();
    }

    /** Oyuncunun ritmini korur ama duraklamaları ve aşırı hızları törpüler. */
    private void normalizeTiming() {
        double total = 0;
        for (int i = 0; i < steps; i++) total += dur[i];
        double mean = clamp(steps * STEP / Math.max(total, 0.001), MIN_SPEED, MAX_SPEED);
        double raw = total / steps, base = STEP / mean;
        for (int i = 0; i < steps; i++) dur[i] = base * clamp(raw <= 0 ? 1 : dur[i] / raw, 0.6, 1.6);
    }

    public void update(double dt) {
        if (!moving) return;
        clock += dt;
        while (moving && clock >= dur[cursor]) {
            clock -= dur[cursor];
            advance();
        }
    }

    void advance() {
        double mx = a * sx[cursor] + b * sy[cursor], my = c * sx[cursor] + d * sy[cursor];
        cursor = (cursor + 1) % steps;
        flown++;
        x += mx;
        y += my;
        for (double[] w : level.winds) {
            if (x < w[0] || x > w[0] + w[2] || y < w[1] || y > w[1] + w[3]) continue;
            x += w[4];
            y += w[5];
            touched |= WIND;
        }
        for (int i = 0; i < level.holes.length; i++) {
            double field = level.holes[i][3];
            if (field == 0) continue;
            double dx = holeX(i) - x, dy = holeY(i) - y, dist = hypot(dx, dy);
            if (dist >= field || dist < 1) continue;
            double k = PULL * (1 - dist / field) / dist;
            x += dx * k;
            y += dy * k;
            touched |= GRAVITY;
        }
        if (x < 0 || x > W) {
            x = x < 0 ? -x : 2 * W - x;
            a = -a;
            b = -b;
            touched |= WALL;
            if (y > 0 && y < H) listener.onBounce(x, y, true);
        }
        for (double[] m : level.moons) reflect(m[0], m[1], m[2] + SOLID_REACH, mx, my, MOON);
        for (double[] q : level.bars) {
            double t = along(q, x, y);
            reflect(q[0] + (q[2] - q[0]) * t, q[1] + (q[3] - q[1]) * t, BAR_R + SOLID_REACH, mx, my, BAR);
        }
        int p = portal(x, y);
        boolean jumped = p >= 0 && !inPortal;
        if (jumped) teleport(p);
        else if (p < 0) inPortal = false;
        pushTrail(jumped);
        if (trailLen > Math.max(FLIGHT_TRAIL, steps)) eatTrail(1);
        idle++;
        collide();
        if (moving && (y < -EXIT || y > H + EXIT || idle > Math.max(MAX_IDLE_STEPS, 3 * steps))) stop(-1);
    }

    /** (cx, cy) merkezli yuvarlak yüzeyden yansıtır. */
    private void reflect(double cx, double cy, double r, double mx, double my, int kind) {
        double nx = x - cx, ny = y - cy, dist = hypot(nx, ny);
        if (dist >= r || dist < 1e-6) return;
        nx /= dist;
        ny /= dist;
        x = cx + nx * r;
        y = cy + ny * r;
        if (mx * nx + my * ny >= 0) return;
        double na = a - 2 * nx * (nx * a + ny * c), nb = b - 2 * nx * (nx * b + ny * d);
        double nc = c - 2 * ny * (nx * a + ny * c), nd = d - 2 * ny * (nx * b + ny * d);
        a = na;
        b = nb;
        c = nc;
        d = nd;
        touched |= kind;
        listener.onBounce(x, y, false);
    }

    /** Çiftin öbür ucuna, aynı göreli konuma taşır. p: çift * 2 + uç */
    private void teleport(int p) {
        double[] q = level.portals[p / 2];
        double s = p % 2 == 0 ? 1 : -1;
        listener.onPortal(x, y);
        x += s * (q[2] - q[0]);
        y += s * (q[3] - q[1]);
        inPortal = true;
        touched |= PORTAL;
    }

    private void collide() {
        if (state != State.FLYING) return;
        int h = hole(x, y);
        if (h >= 0) {
            stop(h);
            return;
        }
        int s = star(x, y, STAR_REACH);
        if (s < 0 || lit[s]) return;
        lit[s] = true;
        litCount++;
        idle = 0;
        listener.onStar(s, litCount);
        if (litCount == lit.length) {
            state = State.WON;
            listener.onWin();
        }
    }

    private void stop(int hole) {
        moving = false;
        if (state != State.FLYING) return;
        state = State.LOST;
        listener.onLost(hole);
    }

    private void pushTrail(boolean jumped) {
        int i = (trailStart + trailLen) % TRAIL;
        tx[i] = (float) x;
        ty[i] = (float) y;
        jump[i] = jumped;
        if (trailLen < TRAIL) trailLen++;
        else trailStart = (trailStart + 1) % TRAIL;
    }

    /** İzin kuyruğunu kısaltır; çizgi durduktan sonra sönme animasyonu için. */
    public void eatTrail(int points) {
        int n = Math.min(points, trailLen);
        trailStart = (trailStart + n) % TRAIL;
        trailLen -= n;
    }

    private int star(double px, double py, double reach) {
        for (int i = 0; i < level.stars.length; i++)
            if (hypot(px - starX(i), py - starY(i)) <= level.stars[i][2] + reach) return i;
        return -1;
    }

    private int hole(double px, double py) {
        for (int i = 0; i < level.holes.length; i++)
            if (hypot(px - holeX(i), py - holeY(i)) <= level.holes[i][2]) return i;
        return -1;
    }

    private int portal(double px, double py) {
        for (int i = 0; i < level.portals.length; i++) {
            double[] q = level.portals[i];
            if (hypot(px - q[0], py - q[1]) <= q[4]) return 2 * i;
            if (hypot(px - q[2], py - q[3]) <= q[4]) return 2 * i + 1;
        }
        return -1;
    }

    /** Çubuk üzerindeki en yakın noktanın oranı (0..1). */
    private static double along(double[] q, double px, double py) {
        double vx = q[2] - q[0], vy = q[3] - q[1];
        return clamp(((px - q[0]) * vx + (py - q[1]) * vy) / (vx * vx + vy * vy), 0, 1);
    }

    static double barDistance(double[] q, double px, double py) {
        double t = along(q, px, py);
        return hypot(px - q[0] - (q[2] - q[0]) * t, py - q[1] - (q[3] - q[1]) * t);
    }

    static double hypot(double p, double q) { return Math.sqrt(p * p + q * q); }

    private static double clamp(double v, double lo, double hi) { return v < lo ? lo : v > hi ? hi : v; }
}
