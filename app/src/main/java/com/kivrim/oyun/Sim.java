package com.kivrim.oyun;

/**
 * Oyunun kuralları. Android'e bağımlı değildir, bu yüzden masaüstünde test edilebilir.
 *
 * Oyuncu bir çizgi çizer; parmağını kaldırınca çizgi aynı hareketi uç uca tekrarlayarak ilerler.
 * Yan duvarlardan seker, yıldızları uyandırır, kara deliğe değerse yutulur. İzlenen yol yalnızca çizimin
 * şekline bağlıdır; hız ve kare süresi sonucu değiştirmez.
 */
public final class Sim {
    public static final float W = 1000f, H = 1700f;
    /** Çizgi bu uzunlukta eşit adımlara bölünür. */
    public static final float STEP = 6f;
    /** Yıldıza bu kadar yaklaşmak yeter; oyuncu lehine cömerttir. */
    public static final float STAR_REACH = 26f;
    /** Kara deliğin parlak diskini sıyırmak affedilir. */
    public static final float HOLE_REACH = 0f;
    static final int MIN_STEPS = 10;
    static final int MAX_STEPS = 450;
    /** Çekim alanının merkeze yakın yerde her adımda uyguladığı en büyük kayma. */
    static final float PULL = 2.6f;
    /** Yeni yıldız uyandırmadan gidilebilecek en uzun yol (adım). Sonsuz döngüleri bitirir. */
    static final int MAX_IDLE_STEPS = 1000;
    static final float EXIT = 120f;
    static final float MIN_SPEED = 750f, MAX_SPEED = 1900f;

    public enum State { READY, DRAWING, FLYING, WON, LOST }

    public interface Listener {
        void onLaunch();
        void onStar(int index, int litCount);
        void onBounce(float x, float y);
        void onWin();
        /** @param hole yutan kara deliğin sırası, çizgi alandan çıktıysa ya da yorulduysa -1 */
        void onLost(int hole);
    }

    public final Level level;
    public final boolean[] lit;
    public State state = State.READY;
    public int litCount;
    /** Çizginin ucu. */
    public float x, y;
    /** Çizgi artık hareket etmiyorsa false. */
    public boolean moving;
    /** Çizim bir yıldızın üstünden geçti mi? */
    public boolean crossedStar;

    /** Ekrana çizilecek iz: son TRAIL nokta, halka tampon. */
    public static final int TRAIL = MAX_STEPS + 10;
    /** Uçarken görünen izin en kısa boyu; uzun çizimlerde bütün çizim görünür. */
    private static final int FLIGHT_TRAIL = 340;
    public final float[] tx = new float[TRAIL], ty = new float[TRAIL];
    public int trailStart, trailLen;

    private final Listener listener;
    private final float[] sx = new float[MAX_STEPS], sy = new float[MAX_STEPS];
    private final float[] dur = new float[MAX_STEPS];
    private int steps;
    private long rawT;
    private int cursor, idle, dir;
    private float clock;

    public Sim(Level level, Listener listener) {
        this.level = level;
        this.listener = listener;
        this.lit = new boolean[level.stars.length];
    }

    public int strokeSteps() { return steps; }

    public void reset() {
        java.util.Arrays.fill(lit, false);
        litCount = 0;
        steps = 0;
        crossedStar = false;
        trailStart = trailLen = 0;
        moving = false;
        state = State.READY;
    }

    /** Çizime başlar. Nokta bir kara deliğin üstündeyse ya da bölüm bittiyse reddeder. */
    public boolean begin(float px, float py, long timeMs) {
        if (state == State.WON || state == State.DRAWING) return false;
        px = clamp(px, 0, W);
        py = clamp(py, 0, H);
        if (touching(level.holes, px, py, HOLE_REACH) >= 0) return false;
        reset();
        state = State.DRAWING;
        x = px;
        y = py;
        rawT = timeMs;
        pushTrail();
        return true;
    }

    public void drag(float px, float py, long timeMs) {
        if (state != State.DRAWING) return;
        px = clamp(px, 0, W);
        py = clamp(py, 0, H);
        float dist = hypot(px - x, py - y);
        int n = (int) (dist / STEP);
        if (n == 0) return; // Kalan küçük mesafe bir sonraki olayda birikir.
        float ux = (px - x) / dist * STEP, uy = (py - y) / dist * STEP;
        float per = Math.max(0, timeMs - rawT) / 1000f / n;
        rawT = timeMs;
        for (int i = 0; i < n; i++) {
            sx[steps] = ux;
            sy[steps] = uy;
            dur[steps] = per;
            steps++;
            x += ux;
            y += uy;
            pushTrail();
            // Yıldızların üstünden çizilebilir; onlar yalnızca uçan ışıkla uyanır.
            if (touching(level.stars, x, y, STAR_REACH) >= 0) crossedStar = true;
            // Parmak kara deliğe değerse ya da çizgi çok uzarsa ışık kendiliğinden yola çıkar.
            if (steps == MAX_STEPS || touching(level.holes, x, y, HOLE_REACH) >= 0) {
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

    private void launch() {
        normalizeTiming();
        state = State.FLYING;
        moving = true;
        cursor = idle = 0;
        dir = 1;
        clock = 0;
        listener.onLaunch();
        collide();
    }

    /** Oyuncunun ritmini korur ama duraklamaları ve aşırı hızları törpüler. */
    private void normalizeTiming() {
        float total = 0;
        for (int i = 0; i < steps; i++) total += dur[i];
        float mean = clamp(steps * STEP / Math.max(total, 0.001f), MIN_SPEED, MAX_SPEED);
        float raw = total / steps;
        float base = STEP / mean;
        for (int i = 0; i < steps; i++) {
            float ratio = raw <= 0 ? 1 : dur[i] / raw;
            dur[i] = base * clamp(ratio, 0.6f, 1.6f);
        }
    }

    public void update(float dt) {
        if (!moving) return;
        clock += dt;
        while (moving && clock >= dur[cursor]) {
            clock -= dur[cursor];
            advance();
        }
    }

    private void advance() {
        x += sx[cursor] * dir;
        y += sy[cursor];
        cursor = (cursor + 1) % steps;
        for (float[] h : level.holes) {
            if (h.length < 4) continue;
            float dx = h[0] - x, dy = h[1] - y, d = hypot(dx, dy);
            if (d >= h[3] || d < 1) continue;
            float k = PULL * (1 - d / h[3]) / d;
            x += dx * k;
            y += dy * k;
        }
        if (x < 0 || x > W) {
            x = x < 0 ? -x : 2 * W - x;
            dir = -dir;
            if (y > 0 && y < H) listener.onBounce(x, y);
        }
        pushTrail();
        if (trailLen > Math.max(FLIGHT_TRAIL, steps)) eatTrail(1);
        idle++;
        collide();
        if (moving && (y < -EXIT || y > H + EXIT || idle > Math.max(MAX_IDLE_STEPS, 3 * steps))) stop(-1);
    }

    private void collide() {
        if (state != State.FLYING) return;
        int t = touching(level.holes, x, y, HOLE_REACH);
        if (t >= 0) {
            stop(t);
            return;
        }
        int l = touching(level.stars, x, y, STAR_REACH);
        if (l < 0 || lit[l]) return;
        lit[l] = true;
        litCount++;
        idle = 0;
        listener.onStar(l, litCount);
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

    private void pushTrail() {
        int i = (trailStart + trailLen) % TRAIL;
        tx[i] = x;
        ty[i] = y;
        if (trailLen < TRAIL) trailLen++;
        else trailStart = (trailStart + 1) % TRAIL;
    }

    /** İzin kuyruğunu kısaltır; çizgi durduktan sonra sönme animasyonu için. */
    public void eatTrail(int points) {
        int n = Math.min(points, trailLen);
        trailStart = (trailStart + n) % TRAIL;
        trailLen -= n;
    }

    private static int touching(float[][] circles, float px, float py, float reach) {
        for (int i = 0; i < circles.length; i++) {
            float[] c = circles[i];
            float r = c[2] + reach, dx = px - c[0], dy = py - c[1];
            if (dx * dx + dy * dy <= r * r) return i;
        }
        return -1;
    }

    private static float hypot(float a, float b) { return (float) Math.sqrt(a * a + b * b); }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
}
