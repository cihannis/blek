package com.kivrim.oyun;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.util.Collections;
import java.util.Random;

/** Menüyü ve oyunu çizer, dokunuşları {@link Sim}'e iletir. */
final class GameView extends View implements Sim.Listener {
    enum Screen { MENU, GAME }

    private static final int BG_TOP = 0xFF0B1030, BG_BOTTOM = 0xFF241B4B;
    private static final int INK = 0xFFFFF4D6, MUTED = 0xFFA9A8CF, THORN = 0xFFFF5C7A;
    private static final int[] LIGHTS = {0xFFFFC24B, 0xFFFF8F6B, 0xFF6FE3B4, 0xFF7CC8FF, 0xFFC79BFF};
    /** İpucu düğmesinin çıkması için gereken başarısız deneme. */
    static final int HINT_AFTER = 1;
    private static final float WIN_PANEL_DELAY = 1.1f;
    private static final int CHUNKS = 18;
    /** Bölümler baştan düzenlendiği için 1.0 sürümünün kaydı kullanılmaz. */
    private static final String PROGRESS = "tamamlanan2";
    private static final int COLUMNS = 4;

    private final Sounds sounds;
    private final SharedPreferences prefs;
    private final float dp;

    Screen screen = Screen.MENU;
    int levelIndex;
    Sim sim;
    int attempts, losses;
    /** Son denemenin sonucu; yeni çizim yola çıkana kadar üstte gösterilir. */
    String result;
    boolean hintOn;
    int completed; // Tamamlanan bölüm sayısı; bir sonraki bölümün kilidini açar.

    // Yerleşim
    float scale = 1, offX, offY;
    private int insetTop, insetBottom;
    final RectF backBtn = new RectF(), hintBtn = new RectF(), soundBtn = new RectF(), playBtn = new RectF();
    final RectF nextBtn = new RectF(), againBtn = new RectF();
    final RectF[] cards = new RectF[Levels.ALL.length];

    // Canlandırma
    private boolean running;
    private long lastFrame;
    private float time, screenAge, winAge, lostAge, hintAge;
    private float[] litAge;
    private int hitThorn = -1;
    private float wallFlash, wallY;
    private boolean wallRight;
    private int pointerId = -1;
    /** Bir önceki çizim, oyuncu düzeltebilsin diye soluk gösterilir. */
    private final Path lastStroke = new Path(), hint = new Path();
    private boolean hasLast;

    private static final int SPARKS = 120;
    private final float[] px = new float[SPARKS], py = new float[SPARKS], vx = new float[SPARKS],
            vy = new float[SPARKS], life = new float[SPARKS];
    private final int[] pc = new int[SPARKS];
    private int nextSpark;
    private final Random random = new Random(7);
    private final float[] stars = new float[90 * 3];

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint();
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RadialGradient[] glows = new RadialGradient[LIGHTS.length];
    private final Path tmp = new Path(), spikes = new Path();
    private final Path[] chunks = new Path[CHUNKS];
    private final DashPathEffect dash = new DashPathEffect(new float[] {4, 22}, 0);
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    GameView(Context context, Sounds sounds, SharedPreferences prefs) {
        super(context);
        this.sounds = sounds;
        this.prefs = prefs;
        dp = getResources().getDisplayMetrics().density;
        completed = Math.min(prefs.getInt(PROGRESS, 0), Levels.ALL.length);
        sounds.enabled = prefs.getBoolean("ses", true);
        for (int i = 0; i < cards.length; i++) cards[i] = new RectF();
        for (int i = 0; i < CHUNKS; i++) chunks[i] = new Path();
        for (int i = 0; i < stars.length; i++) stars[i] = random.nextFloat();
        for (int i = 0; i < LIGHTS.length; i++) {
            int c = LIGHTS[i];
            glows[i] = new RadialGradient(0, 0, 1, new int[] {alpha(c, 0.75f), alpha(c, 0.22f), alpha(c, 0)},
                    new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);
        }
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 0; i < 22; i++) {
            double a = Math.PI * i / 11, r = i % 2 == 0 ? 1 : 0.62;
            float sx = (float) (Math.cos(a) * r), sy = (float) (Math.sin(a) * r);
            if (i == 0) spikes.moveTo(sx, sy);
            else spikes.lineTo(sx, sy);
        }
        spikes.close();
        setContentDescription("Kıvrım oyun alanı");
    }

    // ---- Akış ----

    void setRunning(boolean on) {
        running = on;
        lastFrame = 0;
        if (on) postInvalidateOnAnimation();
        else if (sim != null) {
            sim.cancel();
            pointerId = -1;
        }
    }

    /** Menüdeki büyük düğmenin açacağı bölüm. */
    int nextLevel() { return completed < Levels.ALL.length ? completed : 0; }

    boolean unlocked(int index) { return index <= completed; }

    void openLevel(int index) {
        levelIndex = index;
        sim = new Sim(Levels.ALL[index], this);
        litAge = new float[sim.lit.length];
        attempts = losses = 0;
        result = null;
        hasLast = false;
        pointerId = -1;
        hitThorn = -1;
        java.util.Arrays.fill(life, 0);
        float[] s = sim.level.solution;
        hint.rewind();
        hint.moveTo(s[0], s[1]);
        for (int i = 2; i < s.length; i += 2) hint.lineTo(s[i], s[i + 1]);
        setHint(index == 0 && completed == 0);
        show(Screen.GAME);
    }

    private void setHint(boolean on) {
        hintOn = on;
        hintAge = 0;
    }

    private void show(Screen s) {
        screen = s;
        screenAge = 0;
    }

    /** @return geri tuşu oyun içinde kullanıldıysa true */
    boolean goBack() {
        if (screen == Screen.MENU) return false;
        sim.reset();
        pointerId = -1;
        show(Screen.MENU);
        return true;
    }

    private boolean winPanel() { return sim.state == Sim.State.WON && winAge > WIN_PANEL_DELAY; }

    @Override public void onLaunch() {
        attempts++;
        result = null;
        lastStroke.rewind();
        for (int k = 0; k < sim.trailLen; k++) {
            int i = (sim.trailStart + k) % Sim.TRAIL;
            if (k == 0) lastStroke.moveTo(sim.tx[i], sim.ty[i]);
            else lastStroke.lineTo(sim.tx[i], sim.ty[i]);
        }
        hasLast = true;
        sounds.launch();
    }

    @Override public void onLantern(int index, int litCount) {
        litAge[index] = 0;
        float[] l = sim.level.lanterns[index];
        burst(l[0], l[1], l[2], LIGHTS[index % LIGHTS.length], 16);
        sounds.lantern(litCount);
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override public void onBounce(float x, float y) {
        wallFlash = 1;
        wallY = y;
        wallRight = x > Sim.W / 2;
        sounds.bounce();
    }

    @Override public void onWin() {
        winAge = 0;
        hintOn = false;
        if (levelIndex + 1 > completed) {
            completed = levelIndex + 1;
            prefs.edit().putInt(PROGRESS, completed).apply();
        }
        sounds.win();
    }

    @Override public void onLost(int thorn) {
        lostAge = 0;
        hitThorn = thorn;
        losses++;
        result = thorn >= 0 ? "Dikene çarptın, etrafından dolan"
                : sim.lit.length == 1 ? "Işık fenere ulaşmadı, tekrar dene"
                : sim.litCount + "/" + sim.lit.length + " fener yandı, hepsini tek çizgide yak";
        sounds.lose();
        if (thorn >= 0) {
            burst(sim.x, sim.y, 4, THORN, 14);
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    }

    private void burst(float x, float y, float r, int color, int n) {
        for (int i = 0; i < n; i++) {
            double a = random.nextFloat() * 2 * Math.PI;
            float v = 90 + random.nextFloat() * 260, c = (float) Math.cos(a), s = (float) Math.sin(a);
            int k = nextSpark++ % SPARKS;
            px[k] = x + c * r;
            py[k] = y + s * r;
            vx[k] = c * v;
            vy[k] = s * v;
            life[k] = 0.6f + random.nextFloat() * 0.5f;
            pc[k] = color;
        }
    }

    // ---- Dokunma ----

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            down(e);
        } else if (pointerId >= 0) {
            int i = e.findPointerIndex(pointerId);
            boolean ours = e.getPointerId(e.getActionIndex()) == pointerId;
            if (action == MotionEvent.ACTION_MOVE && i >= 0) {
                for (int h = 0; h < e.getHistorySize(); h++)
                    dragTo(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h));
                dragTo(e.getX(i), e.getY(i), e.getEventTime());
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP && ours) {
                sim.end();
                pointerId = -1;
            } else if (action == MotionEvent.ACTION_CANCEL) {
                sim.cancel();
                pointerId = -1;
            }
        }
        return true;
    }

    private void down(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        if (screen == Screen.MENU) {
            if (playBtn.contains(x, y)) {
                openLevel(nextLevel());
                return;
            }
            for (int i = 0; i < cards.length; i++) {
                if (cards[i].contains(x, y) && unlocked(i)) {
                    openLevel(i);
                    return;
                }
            }
            if (soundBtn.contains(x, y)) {
                sounds.enabled = !sounds.enabled;
                prefs.edit().putBoolean("ses", sounds.enabled).apply();
                sounds.lantern(1);
            }
            return;
        }
        if (backBtn.contains(x, y)) {
            goBack();
        } else if (winPanel()) {
            if (nextBtn.contains(x, y)) {
                if (levelIndex + 1 < Levels.ALL.length) openLevel(levelIndex + 1);
                else goBack();
            } else if (againBtn.contains(x, y)) {
                openLevel(levelIndex);
            }
        } else if (losses >= HINT_AFTER && hintBtn.contains(x, y)) {
            setHint(!hintOn);
        } else if (sim.begin((x - offX) / scale, (y - offY) / scale, e.getEventTime())) {
            pointerId = e.getPointerId(0);
        }
    }

    private void dragTo(float x, float y, long t) {
        if (sim.state != Sim.State.DRAWING) return;
        sim.drag((x - offX) / scale, (y - offY) / scale, t);
    }

    // ---- Yerleşim ----

    @Override
    @SuppressWarnings("deprecation")
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        insetTop = insets.getSystemWindowInsetTop();
        insetBottom = insets.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
            insetTop = Math.max(insetTop, insets.getDisplayCutout().getSafeInsetTop());
            insetBottom = Math.max(insetBottom, insets.getDisplayCutout().getSafeInsetBottom());
        }
        layoutUi(getWidth(), getHeight());
        return insets;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        layoutUi(w, h);
        // Kenardan başlayan çizimler sistemin geri hareketi sanılmasın.
        if (Build.VERSION.SDK_INT >= 29)
            setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, w, h)));
    }

    private void layoutUi(int w, int h) {
        if (w == 0 || h == 0) return;
        bg.setShader(new LinearGradient(0, 0, 0, h, BG_TOP, BG_BOTTOM, Shader.TileMode.CLAMP));
        float usable = h - insetTop - insetBottom;
        scale = Math.min(w / Sim.W, usable / Sim.H);
        offX = (w - Sim.W * scale) / 2;
        float spare = usable - Sim.H * scale;
        // Boşluk önce üst çubuğa, kalanı iki yana paylaştırılır.
        offY = insetTop + Math.min(spare, Math.max(spare / 2, 40 * dp));

        float b = 52 * dp, top = insetTop + 6 * dp;
        backBtn.set(6 * dp, top, 6 * dp + b, top + b);
        hintBtn.set(w - 6 * dp - b, top, w - 6 * dp, top + b);

        float gw = Math.min(w - 40 * dp, 420 * dp), playY = insetTop + usable * 0.40f;
        playBtn.set((w - gw) / 2 + 8 * dp, playY, (w + gw) / 2 - 8 * dp, playY + 56 * dp);
        float cell = gw / COLUMNS, rowH = Math.min(cell, usable * 0.13f), gridY = playBtn.bottom + 16 * dp;
        for (int i = 0; i < cards.length; i++) {
            int row = i / COLUMNS, inRow = Math.min(COLUMNS, cards.length - row * COLUMNS);
            float left = (w - inRow * cell) / 2 + i % COLUMNS * cell;
            cards[i].set(left, gridY + row * rowH, left + cell, gridY + (row + 1) * rowH);
        }
        soundBtn.set(w / 2f - 70 * dp, h - insetBottom - 72 * dp, w / 2f + 70 * dp, h - insetBottom - 20 * dp);

        float bw = Math.min(w - 80 * dp, 300 * dp), by = insetTop + usable * 0.56f;
        nextBtn.set((w - bw) / 2, by, (w + bw) / 2, by + 56 * dp);
        againBtn.set((w - bw) / 2, by + 68 * dp, (w + bw) / 2, by + 120 * dp);
    }

    // ---- Kareler ----

    @Override
    protected void onDraw(Canvas canvas) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1e9f, 0.05f);
        lastFrame = now;
        if (running) advance(dt);
        render(canvas);
        if (running) postInvalidateOnAnimation();
    }

    void advance(float dt) {
        time += dt;
        screenAge += dt;
        if (screen != Screen.GAME) return;
        winAge += dt;
        lostAge += dt;
        hintAge += dt;
        for (int i = 0; i < litAge.length; i++) litAge[i] += dt;
        wallFlash = Math.max(0, wallFlash - dt * 2.2f);
        sim.update(dt);
        if (!sim.moving && (sim.state == Sim.State.LOST || sim.state == Sim.State.WON))
            sim.eatTrail(Math.max(1, Math.round(dt * 700)));
        // Fenerler söner ki ilerleme korunuyor sanılmasın.
        if (sim.state == Sim.State.LOST && sim.trailLen == 0 && lostAge > 0.9f) sim.reset();
        for (int i = 0; i < SPARKS; i++) {
            if (life[i] <= 0) continue;
            life[i] -= dt;
            px[i] += vx[i] * dt;
            py[i] += vy[i] * dt;
            vx[i] *= 1 - 2 * dt;
            vy[i] *= 1 - 2 * dt;
        }
    }

    void render(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, bg);
        for (int i = 0; i < stars.length; i += 3) {
            float tw = 0.25f + 0.2f * (float) Math.sin(time * (0.6f + stars[i + 2]) + i);
            fill.setColor(alpha(Color.WHITE, tw));
            c.drawCircle(stars[i] * w, stars[i + 1] * h, (0.5f + stars[i + 2]) * dp, fill);
        }
        if (screen == Screen.MENU) drawMenu(c, w);
        else drawGame(c, w, h);
        float veil = 1 - screenAge / 0.3f;
        if (veil > 0) c.drawColor(alpha(BG_TOP, veil));
    }

    private void drawMenu(Canvas c, int w) {
        float cx = w / 2f, titleY = playBtn.top - 78 * dp;
        // Başlığın üstünde kendini tekrarlayan bir kıvrım
        float span = Math.min(w * 0.62f, 300 * dp), base = titleY - 82 * dp;
        tmp.rewind();
        float phase = time * 0.9f, headX = 0, headY = 0;
        for (int i = 0; i <= 120; i++) {
            float u = i / 120f;
            double a = u * 6 * Math.PI - phase * 2;
            headX = cx - span / 2 + u * span + (float) Math.cos(a) * 20 * dp;
            headY = base + (float) Math.sin(a) * 22 * dp;
            if (i == 0) tmp.moveTo(headX, headY);
            else tmp.lineTo(headX, headY);
        }
        strokeGlow(c, tmp, LIGHTS[0], 1, 3 * dp);
        drawGlow(c, headX, headY, 26 * dp, 0, 1);

        label(c, "Kıvrım", cx, titleY, 52 * dp, INK, light, w);
        label(c, "Çiz, bırak, ışık yoluna devam etsin", cx, titleY + 34 * dp, 16 * dp, MUTED, null, w - 32 * dp);

        int next = nextLevel();
        fill.setColor(LIGHTS[0]);
        c.drawRoundRect(playBtn, 28 * dp, 28 * dp, fill);
        String play = completed == 0 ? "Başla" : completed == cards.length ? "Baştan oyna" : (next + 1) + ". bölümden devam et";
        label(c, play, cx, playBtn.centerY() + 6 * dp, 18 * dp, BG_TOP, medium, playBtn.width() - 24 * dp);

        for (int i = 0; i < cards.length; i++) {
            RectF r = cards[i];
            boolean open = unlocked(i), done = i < completed;
            int ci = i % LIGHTS.length;
            float x = r.centerX(), y = r.centerY(), rad = Math.min(r.width(), r.height()) * 0.36f;
            if (done) {
                drawGlow(c, x, y, rad * 1.9f, ci, 0.8f);
                fill.setColor(LIGHTS[ci]);
                c.drawCircle(x, y, rad, fill);
            } else {
                fill.setColor(alpha(LIGHTS[ci], open ? 0.18f : 0.05f));
                c.drawCircle(x, y, rad, fill);
                line.setColor(alpha(LIGHTS[ci], open ? 1 : 0.3f));
                line.setStrokeWidth(2 * dp);
                c.drawCircle(x, y, rad, line);
            }
            label(c, String.valueOf(i + 1), x, y + 7 * dp, 20 * dp, done ? BG_TOP : open ? INK : alpha(MUTED, 0.6f), medium, r.width());
        }
        label(c, sounds.enabled ? "Ses: Açık" : "Ses: Kapalı", cx, soundBtn.centerY() + 6 * dp, 16 * dp, INK, null, w);
    }

    private void drawGame(Canvas c, int w, int h) {
        c.save();
        c.translate(offX, offY);
        c.scale(scale, scale);
        drawWalls(c, h);
        Level lv = sim.level;
        for (int i = 0; i < lv.thorns.length; i++) drawThorn(c, lv.thorns[i], i);
        for (int i = 0; i < lv.lanterns.length; i++) drawLantern(c, lv.lanterns[i], i);
        boolean idle = sim.state == Sim.State.READY || sim.state == Sim.State.LOST;
        if (hasLast && idle) dashed(c, lastStroke, INK, 0.38f);
        if (hintOn && idle && sim.trailLen == 0) drawHint(c);
        drawTrail(c);
        for (int i = 0; i < SPARKS; i++) {
            if (life[i] <= 0) continue;
            fill.setColor(alpha(pc[i], Math.min(1, life[i] * 1.6f)));
            c.drawCircle(px[i], py[i], 2 + 6 * life[i], fill);
        }
        c.restore();
        drawHud(c, w);
        if (winPanel()) drawWin(c, w, h);
    }

    private void drawWalls(Canvas c, int h) {
        float top = -offY / scale, bottom = (h - offY) / scale;
        line.setStrokeWidth(4);
        line.setColor(alpha(MUTED, 0.28f));
        c.drawLine(2, top, 2, bottom, line);
        c.drawLine(Sim.W - 2, top, Sim.W - 2, bottom, line);
        if (wallFlash > 0) {
            float x = wallRight ? Sim.W - 4 : 4, len = 60 + 160 * (1 - wallFlash);
            line.setStrokeWidth(10);
            line.setColor(alpha(INK, wallFlash));
            c.drawLine(x, wallY - len, x, wallY + len, line);
        }
    }

    private void drawLantern(Canvas c, float[] l, int i) {
        int ci = i % LIGHTS.length, col = LIGHTS[ci];
        float r = l[2];
        if (sim.lit[i]) {
            float a = litAge[i], pop = 1 + 0.25f * (float) (Math.exp(-5 * a) * Math.cos(14 * a));
            drawGlow(c, l[0], l[1], r * 2.4f, ci, 1);
            fill.setColor(col);
            c.drawCircle(l[0], l[1], r * pop, fill);
            fill.setColor(alpha(Color.WHITE, 0.55f));
            c.drawCircle(l[0], l[1], r * 0.45f * pop, fill);
            if (a < 0.7f) {
                line.setColor(alpha(col, 1 - a / 0.7f));
                line.setStrokeWidth(6 * (1 - a / 0.7f) + 1);
                c.drawCircle(l[0], l[1], r * (1 + 2.2f * a), line);
            }
        } else {
            float breathe = 0.5f + 0.5f * (float) Math.sin(time * 1.8f + i * 1.3f);
            fill.setColor(alpha(col, 0.14f + 0.08f * breathe));
            c.drawCircle(l[0], l[1], r, fill);
            line.setColor(col);
            line.setStrokeWidth(5);
            c.drawCircle(l[0], l[1], r - 2.5f, line);
            fill.setColor(alpha(col, 0.75f));
            c.drawCircle(l[0], l[1], r * 0.16f, fill);
        }
    }

    private void drawThorn(Canvas c, float[] t, int i) {
        float shake = 0;
        if (i == hitThorn && sim.state == Sim.State.LOST && lostAge < 0.4f)
            shake = (float) Math.sin(lostAge * 70) * 10 * (1 - lostAge / 0.4f);
        c.save();
        c.translate(t[0] + shake, t[1]);
        c.rotate(time * 12 * (i % 2 == 0 ? 1 : -1));
        c.scale(t[2], t[2]);
        fill.setColor(0xFF150A1E);
        c.drawPath(spikes, fill);
        line.setColor(THORN);
        line.setStrokeWidth(0.09f);
        c.drawPath(spikes, line);
        c.restore();
    }

    private void dashed(Canvas c, Path p, int color, float a) {
        line.setPathEffect(dash);
        line.setStrokeWidth(9);
        line.setColor(alpha(color, a));
        c.drawPath(p, line);
        line.setPathEffect(null);
    }

    /** Örnek çizimi hayalet bir parmakla tekrar tekrar gösterir. */
    private void drawHint(Canvas c) {
        dashed(c, hint, LIGHTS[2], 0.85f);
        float[] s = sim.level.solution;
        float u = hintAge % 2.2f / 1.4f;
        if (u > 1) return;
        float f = u * (s.length / 2 - 1);
        int k = Math.min((int) f, s.length / 2 - 2);
        f -= k;
        float x = s[2 * k] + (s[2 * k + 2] - s[2 * k]) * f, y = s[2 * k + 1] + (s[2 * k + 3] - s[2 * k + 1]) * f;
        fill.setColor(alpha(Color.WHITE, 0.3f));
        c.drawCircle(x, y, 38, fill);
        fill.setColor(Color.WHITE);
        c.drawCircle(x, y, 15, fill);
    }

    /** İz, kuyruğa doğru incelip solan parçalar halinde çizilir. */
    private void drawTrail(Canvas c) {
        int n = sim.trailLen;
        if (n < 2) return;
        int per = Math.max(2, (int) Math.ceil(Sim.TRAIL / (float) CHUNKS));
        int used = 0;
        for (int end = n - 1; end > 0 && used < CHUNKS; end -= per, used++) {
            int start = Math.max(0, end - per);
            Path p = chunks[used];
            p.rewind();
            for (int k = start; k <= end; k++) {
                int i = (sim.trailStart + k) % Sim.TRAIL;
                if (k == start) p.moveTo(sim.tx[i], sim.ty[i]);
                else p.lineTo(sim.tx[i], sim.ty[i]);
            }
        }
        line.setStrokeCap(Paint.Cap.BUTT);
        for (int pass = 0; pass < 4; pass++) {
            for (int j = used - 1; j >= 0; j--) {
                float f = 1 - j / (float) CHUNKS;
                line.setColor(pass < 3 ? alpha(LIGHTS[0], 0.09f * f) : alpha(INK, 0.15f + 0.85f * f));
                line.setStrokeWidth(pass < 3 ? (58 - 16 * pass) * f : 5 + 11 * f);
                c.drawPath(chunks[j], line);
            }
        }
        line.setStrokeCap(Paint.Cap.ROUND);
        if (sim.moving || sim.state == Sim.State.DRAWING) {
            drawGlow(c, sim.x, sim.y, 60, 0, 1);
            fill.setColor(Color.WHITE);
            c.drawCircle(sim.x, sim.y, 13, fill);
        }
    }

    private void drawHud(Canvas c, int w) {
        float cy = backBtn.centerY(), cx = backBtn.centerX();
        line.setColor(INK);
        line.setStrokeWidth(2.5f * dp);
        tmp.rewind();
        tmp.moveTo(cx + 4 * dp, cy - 9 * dp);
        tmp.lineTo(cx - 5 * dp, cy);
        tmp.lineTo(cx + 4 * dp, cy + 9 * dp);
        c.drawPath(tmp, line);
        label(c, (levelIndex + 1) + ". " + sim.level.name, w / 2f, cy + 1 * dp, 18 * dp, INK, medium, w / 2f);
        label(c, result != null ? result : attempts == 0 ? sim.level.tip : "Deneme " + attempts, w / 2f, cy + 20 * dp, 14 * dp, MUTED, null, w * 0.7f);
        if (losses >= HINT_AFTER && sim.state != Sim.State.WON) {
            fill.setColor(alpha(LIGHTS[2], hintOn ? 0.35f : 0.16f));
            c.drawCircle(hintBtn.centerX(), cy, 22 * dp, fill);
            label(c, "?", hintBtn.centerX(), cy + 8 * dp, 23 * dp, LIGHTS[2], medium, w);
        }
    }

    private void drawWin(Canvas c, int w, int h) {
        float a = Math.min(1, (winAge - WIN_PANEL_DELAY) / 0.35f);
        c.drawColor(alpha(BG_TOP, 0.86f * a));
        boolean last = levelIndex + 1 == Levels.ALL.length;
        float y = nextBtn.top - 96 * dp;
        label(c, last ? "Gece aydınlandı" : "Harika!", w / 2f, y, 40 * dp, alpha(INK, a), light, w - 40 * dp);
        String sub = attempts == 1 ? "İlk denemede başardın" : attempts + " denemede başardın";
        label(c, last ? "Bütün bölümleri tamamladın · " + sub.toLowerCase(new java.util.Locale("tr")) : sub,
                w / 2f, y + 36 * dp, 16 * dp, alpha(MUTED, a), null, w - 40 * dp);
        fill.setColor(alpha(LIGHTS[0], a));
        c.drawRoundRect(nextBtn, 28 * dp, 28 * dp, fill);
        label(c, last ? "Menüye dön" : "Sonraki bölüm", w / 2f, nextBtn.centerY() + 6 * dp, 18 * dp, alpha(BG_TOP, a), medium, w);
        label(c, "Tekrar oyna", w / 2f, againBtn.centerY() + 6 * dp, 17 * dp, alpha(INK, a), null, w);
        // Geri düğmesi panelin üstünde de görünür kalsın.
        drawHud(c, w);
    }

    // ---- Çizim yardımcıları ----

    private void label(Canvas c, String s, float x, float y, float size, int color, Typeface face, float maxWidth) {
        text.setTypeface(face == null ? Typeface.DEFAULT : face);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(size);
        float width = text.measureText(s);
        if (width > maxWidth) text.setTextSize(size * maxWidth / width);
        text.setColor(color);
        c.drawText(s, x, y, text);
    }

    private void drawGlow(Canvas c, float x, float y, float r, int light, float a) {
        c.save();
        c.translate(x, y);
        c.scale(r, r);
        glow.setShader(glows[light]);
        glow.setAlpha(Math.round(255 * a));
        c.drawCircle(0, 0, 1, glow);
        c.restore();
    }

    private void strokeGlow(Canvas c, Path p, int color, float a, float width) {
        line.setColor(alpha(color, 0.09f * a));
        for (int k = 6; k >= 3; k--) {
            line.setStrokeWidth(width * k * 0.9f);
            c.drawPath(p, line);
        }
        line.setColor(alpha(INK, a));
        line.setStrokeWidth(width);
        c.drawPath(p, line);
    }

    private static int alpha(int color, float a) {
        int v = Math.round(255 * Math.max(0, Math.min(1, a)));
        return color & 0xFFFFFF | v << 24;
    }
}
