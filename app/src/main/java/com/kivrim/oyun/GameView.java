package com.kivrim.oyun;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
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

    private static final int BG_TOP = Space.TOP;
    private static final int INK = 0xFFFFF4D6, MUTED = 0xFFA9A8CF, HOLE = 0xFFFF6A3D;
    private static final int[] LIGHTS = {0xFFFFC24B, 0xFFFF8F6B, 0xFF6FE3B4, 0xFF7CC8FF, 0xFFC79BFF};
    /** İpucu düğmesinin çıkması için gereken başarısız deneme. */
    static final int HINT_AFTER = 1;
    private static final float WIN_PANEL_DELAY = 1.9f;
    private static final int CHUNKS = 18;
    /** Bölümler baştan düzenlendiği için 1.0 sürümünün kaydı kullanılmaz. */
    private static final String PROGRESS = "tamamlanan2";
    private static final int COLUMNS = 6;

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
    private int insetTop, insetBottom, width, height;
    final RectF backBtn = new RectF(), hintBtn = new RectF(), soundBtn = new RectF(), playBtn = new RectF();
    final RectF nextBtn = new RectF(), againBtn = new RectF();
    final RectF[] cards = new RectF[Levels.ALL.length];

    // Canlandırma
    private boolean running;
    private long lastFrame;
    private float time, screenAge, winAge, lostAge, hintAge;
    private float[] litAge;
    private int hitHole = -1;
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
    private final float[] dust = new float[90 * 3];

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmap = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint disk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private Bitmap sky, galaxy;
    private int skyIndex = -1;
    private float shed;
    private final Matrix diskTurn = new Matrix();
    private final SweepGradient diskShader = new SweepGradient(0, 0,
            new int[] {0xF0FFE0B0, 0xD0FF8A3D, 0x60C0306A, 0xC0FF7038, 0xF0FFE0B0}, null);
    private final RadialGradient holeGlow = new RadialGradient(0, 0, 2.4f,
            new int[] {0xB0FF6A3D, 0x90FF5A3A, 0x30A02A80, 0x00A02A80}, new float[] {0, 0.38f, 0.65f, 1}, Shader.TileMode.CLAMP);
    private final Path flare = new Path();
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RadialGradient[] glows = new RadialGradient[LIGHTS.length];
    private final RadialGradient[] cores = new RadialGradient[LIGHTS.length];
    private final Path tmp = new Path();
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
        for (int i = 0; i < dust.length; i++) dust[i] = random.nextFloat();
        for (int i = 0; i < LIGHTS.length; i++) {
            int c = LIGHTS[i];
            glows[i] = new RadialGradient(0, 0, 1, new int[] {alpha(c, 0.75f), alpha(c, 0.22f), alpha(c, 0)},
                    new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);
            cores[i] = new RadialGradient(0, 0, 1, new int[] {Color.WHITE, Color.WHITE, c, c},
                    new float[] {0, 0.3f, 0.8f, 1}, Shader.TileMode.CLAMP);
        }
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        flare.moveTo(0, -1);
        flare.cubicTo(0.05f, -0.16f, 0.16f, -0.05f, 1, 0);
        flare.cubicTo(0.16f, 0.05f, 0.05f, 0.16f, 0, 1);
        flare.cubicTo(-0.05f, 0.16f, -0.16f, 0.05f, -1, 0);
        flare.cubicTo(-0.16f, -0.05f, -0.05f, -0.16f, 0, -1);
        flare.close();
        disk.setStyle(Paint.Style.STROKE);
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
        hitHole = -1;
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

    /** Menünün ve her bölümün bulutsusu ayrıdır; yalnızca değişince yeniden üretilir. */
    private void paintSky() {
        int index = screen == Screen.MENU ? 0 : levelIndex + 1;
        if (width == 0 || index == skyIndex) return;
        skyIndex = index;
        sky = Space.nebula(width, height, index);
    }

    private void show(Screen s) {
        screen = s;
        screenAge = 0;
        paintSky();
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

    @Override public void onStar(int index, int litCount) {
        litAge[index] = 0;
        float[] l = sim.level.stars[index];
        burst(l[0], l[1], l[2], LIGHTS[index % LIGHTS.length], 16);
        sounds.star(litCount);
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

    @Override public void onLost(int hole) {
        lostAge = 0;
        hitHole = hole;
        losses++;
        result = sim.crossedStar && sim.litCount == 0 && hole < 0
                ? "Yıldızlar çizerken değil, ışık uçarken uyanır"
                : hole >= 0 ? "Kara delik ışığı yuttu, etrafından dolan"
                : sim.lit.length == 1 ? "Işık yıldıza ulaşmadı, tekrar dene"
                : sim.litCount + "/" + sim.lit.length + " yıldız uyandı, hepsini tek çizgide uyandır";
        if (hole < 0) {
            sounds.lose();
        } else {
            sounds.hole();
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    }

    private void burst(float x, float y, float r, int color, int n) {
        for (int i = 0; i < n; i++) {
            double a = random.nextFloat() * 2 * Math.PI;
            float v = 90 + random.nextFloat() * 260, c = (float) Math.cos(a), s = (float) Math.sin(a);
            spark(x + c * r, y + s * r, c * v, s * v, 0.6f + random.nextFloat() * 0.5f, color);
        }
    }

    private void spark(float x, float y, float dx, float dy, float seconds, int color) {
        int k = nextSpark++ % SPARKS;
        px[k] = x;
        py[k] = y;
        vx[k] = dx;
        vy[k] = dy;
        life[k] = seconds;
        pc[k] = color;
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
                sounds.star(1);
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
        if (sky == null || width != w || height != h) {
            width = w;
            height = h;
            galaxy = Space.galaxy(Math.min(768, Math.round(Math.min(w * 0.88f, 330 * dp))));
            skyIndex = -1;
            paintSky();
        }
        float usable = h - insetTop - insetBottom;
        scale = Math.min(w / Sim.W, usable / Sim.H);
        offX = (w - Sim.W * scale) / 2;
        float spare = usable - Sim.H * scale;
        // Boşluk önce üst çubuğa, kalanı iki yana paylaştırılır.
        offY = insetTop + Math.min(spare, Math.max(spare / 2, 40 * dp));

        float b = 52 * dp, top = insetTop + 6 * dp;
        backBtn.set(6 * dp, top, 6 * dp + b, top + b);
        hintBtn.set(w - 6 * dp - b, top, w - 6 * dp, top + b);

        float gw = Math.min(w - 40 * dp, 420 * dp), playY = insetTop + usable * 0.375f;
        playBtn.set((w - gw) / 2 + 8 * dp, playY, (w + gw) / 2 - 8 * dp, playY + 56 * dp);
        float cell = gw / COLUMNS, rowH = Math.min(cell, usable * 0.095f), gridY = playBtn.bottom + 16 * dp;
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
        if (sim.moving && (shed += dt) > 0.022f) {
            shed = 0;
            spark(sim.x, sim.y, (random.nextFloat() - 0.5f) * 70, (random.nextFloat() - 0.5f) * 70, 0.35f + random.nextFloat() * 0.4f, 0xFFCFE4FF);
        }
        if (!sim.moving && (sim.state == Sim.State.LOST || sim.state == Sim.State.WON))
            sim.eatTrail(Math.max(1, Math.round(dt * 700)));
        // Yıldızlar söner ki ilerleme korunuyor sanılmasın.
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
        if (sky == null || w == 0) return;
        tmpRect.set(0, 0, w, h);
        c.drawBitmap(sky, null, tmpRect, bitmap);
        for (int i = 0; i < dust.length; i += 3) {
            float tw = 0.35f + 0.3f * (float) Math.sin(time * (0.6f + 1.4f * dust[i + 2]) + i);
            float x = dust[i] * w, y = (dust[i + 1] + time * 0.0012f * (0.3f + dust[i + 2])) % 1 * h;
            if (i % 27 == 0) {
                drawFlare(c, x, y, (4 + 5 * dust[i + 2]) * dp * (0.7f + tw), alpha(0xFFDCE4FF, tw));
            } else {
                fill.setColor(alpha(Color.WHITE, tw));
                c.drawCircle(x, y, (0.4f + 0.9f * dust[i + 2]) * dp, fill);
            }
        }
        if (screen == Screen.MENU) drawMenu(c, w);
        else drawGame(c, w, h);
        float veil = 1 - screenAge / 0.3f;
        if (veil > 0) c.drawColor(alpha(BG_TOP, veil));
    }

    private void drawMenu(Canvas c, int w) {
        float cx = w / 2f, titleY = playBtn.top - 78 * dp;
        float r0 = Math.min(w * 0.44f, 165 * dp), gy = titleY - 98 * dp;
        c.save();
        c.translate(cx, gy);
        c.rotate(-16);
        c.scale(1, 0.46f);
        c.save();
        c.rotate(time * 5);
        tmpRect.set(-r0, -r0, r0, r0);
        c.drawBitmap(galaxy, null, tmpRect, bitmap);
        c.restore();
        // Galaksinin çevresinde dolanan kuyruklu yıldız
        for (int k = 26; k >= 0; k--) {
            double a = time * 0.8 - k * 0.035;
            float f = 1 - k / 27f, x = (float) Math.cos(a) * r0 * 0.93f, y = (float) Math.sin(a) * r0 * 0.93f;
            c.save();
            c.translate(x, y);
            c.scale(1, 1 / 0.46f);
            if (k == 0) drawGlow(c, 0, 0, 18 * dp, 3, 1);
            fill.setColor(alpha(k == 0 ? Color.WHITE : 0xFFCFE4FF, f));
            c.drawCircle(0, 0, (0.6f + 2.4f * f) * dp, fill);
            c.restore();
        }
        c.restore();

        label(c, "Kıvrım", cx, titleY, 48 * dp, INK, light, w);
        label(c, "Işığı çiz, yıldızları uyandır", cx, titleY + 32 * dp, 16 * dp, MUTED, null, w - 32 * dp);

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
                drawFlare(c, x, y, rad * 1.4f, alpha(LIGHTS[ci], 0.8f));
                fill.setColor(LIGHTS[ci]);
                c.drawCircle(x, y, rad, fill);
            } else {
                fill.setColor(alpha(LIGHTS[ci], open ? 0.18f : 0.05f));
                c.drawCircle(x, y, rad, fill);
                line.setColor(alpha(LIGHTS[ci], open ? 1 : 0.3f));
                line.setStrokeWidth(2 * dp);
                c.drawCircle(x, y, rad, line);
            }
            label(c, String.valueOf(i + 1), x, y + 6 * dp, 17 * dp, done ? BG_TOP : open ? INK : alpha(MUTED, 0.6f), medium, r.width());
        }
        label(c, sounds.enabled ? "Ses: Açık" : "Ses: Kapalı", cx, soundBtn.centerY() + 6 * dp, 16 * dp, INK, null, w);
    }

    private void drawGame(Canvas c, int w, int h) {
        c.save();
        c.translate(offX, offY);
        c.scale(scale, scale);
        drawWalls(c, h);
        Level lv = sim.level;
        if (sim.state == Sim.State.WON) drawConstellation(c);
        for (int i = 0; i < lv.holes.length; i++) drawHole(c, lv.holes[i], i);
        for (int i = 0; i < lv.stars.length; i++) drawStar(c, lv.stars[i], i);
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

    private void drawStar(Canvas c, float[] l, int i) {
        int ci = i % LIGHTS.length, col = LIGHTS[ci];
        float r = l[2];
        if (sim.lit[i]) {
            float a = litAge[i], pop = 1 + 0.25f * (float) (Math.exp(-5 * a) * Math.cos(14 * a));
            float grow = Math.min(1, a * 5), twinkle = 1 + 0.07f * (float) Math.sin(time * 3 + i * 2);
            drawGlow(c, l[0], l[1], r * 2.6f, ci, 1);
            drawFlare(c, l[0], l[1], r * 2.1f * grow * twinkle, alpha(col, 0.8f));
            drawOrb(c, cores[ci], l[0], l[1], r * 0.85f * pop, 1);
            if (a < 0.7f) {
                line.setColor(alpha(col, 1 - a / 0.7f));
                line.setStrokeWidth(6 * (1 - a / 0.7f) + 1);
                c.drawCircle(l[0], l[1], r * (1 + 2.2f * a), line);
            }
        } else {
            // Uyuyan yıldız: dokunma alanını gösteren halka ve ortasında sönük bir pırıltı.
            float breathe = 0.5f + 0.5f * (float) Math.sin(time * 1.8f + i * 1.3f);
            drawGlow(c, l[0], l[1], r, ci, 0.30f + 0.15f * breathe);
            line.setColor(alpha(col, 0.9f));
            line.setStrokeWidth(4.5f);
            c.drawCircle(l[0], l[1], r - 2.25f, line);
            drawFlare(c, l[0], l[1], r * (0.42f + 0.1f * breathe), alpha(col, 0.9f));
        }
    }

    /** Kara delik: ışıklı toplanma diski, foton halkası ve içe akan toz. */
    private void drawHole(Canvas c, float[] t, int i) {
        boolean fed = i == hitHole && sim.state == Sim.State.LOST && lostAge < 0.7f;
        float pulse = fed ? (float) Math.sin(lostAge / 0.7f * Math.PI) : 0;
        if (t.length > 3) {
            // Çekim alanı: merkeze doğru daralan halkalar
            fill.setColor(alpha(0xFF8A4BFF, 0.07f));
            c.drawCircle(t[0], t[1], t[3], fill);
            line.setStrokeWidth(3);
            for (int k = 0; k < 3; k++) {
                float u = (time * 0.22f + k / 3f) % 1;
                line.setColor(alpha(0xFFB79BFF, 0.55f * (float) Math.sin(u * Math.PI)));
                c.drawCircle(t[0], t[1], t[3] + (t[2] * 1.3f - t[3]) * u, line);
            }
        }
        c.save();
        c.translate(t[0], t[1]);
        c.scale(t[2] * (1 + 0.12f * pulse), t[2] * (1 + 0.12f * pulse));
        glow.setShader(holeGlow);
        glow.setAlpha(255);
        c.drawCircle(0, 0, 2.4f, glow);
        drawDisk(c, i, 180);
        fill.setColor(Color.BLACK);
        c.drawCircle(0, 0, 0.88f, fill);
        line.setColor(alpha(HOLE, 0.45f + 0.5f * pulse));
        line.setStrokeWidth(0.22f);
        c.drawCircle(0, 0, 0.93f, line);
        line.setColor(0xFFFFE3C4);
        line.setStrokeWidth(0.07f);
        c.drawCircle(0, 0, 0.92f, line);
        drawDisk(c, i, 0);
        c.restore();
        if (fed && lostAge < 0.55f) drawSwallowed(c, t);
    }

    /** Diskin arka (180) ya da ön (0) yarısı. */
    private void drawDisk(Canvas c, int i, int from) {
        c.save();
        c.rotate(-20);
        c.scale(1, 0.34f);
        diskTurn.setRotate(time * 80 + i * 70);
        diskShader.setLocalMatrix(diskTurn);
        disk.setShader(diskShader);
        disk.setStrokeWidth(0.42f);
        c.drawArc(-1.36f, -1.36f, 1.36f, 1.36f, from, 180, false, disk);
        for (int k = 0; k < 12; k++) {
            float u = (time * 0.35f + k / 12f + i * 0.13f) % 1;
            double a = k * 2.4 + u * 6;
            float d = 2.3f - 1.1f * u, y = (float) Math.sin(a) * d;
            if (y > 0 != (from == 0)) continue;
            fill.setColor(alpha(0xFFFFC98A, u * 0.9f));
            c.drawCircle((float) Math.cos(a) * d, y, 0.05f, fill);
        }
        c.restore();
    }

    /** Kuyruklu yıldız deliğin çevresinde dönerek içine düşer. */
    private void drawSwallowed(Canvas c, float[] t) {
        double a0 = Math.atan2(sim.y - t[1], sim.x - t[0]);
        for (int k = 0; k < 10; k++) {
            float u = lostAge / 0.55f - k * 0.035f;
            if (u < 0) break;
            double a = a0 + u * u * 9;
            float d = t[2] * (1 - u);
            fill.setColor(alpha(INK, (1 - k / 10f) * (1 - u * 0.5f)));
            c.drawCircle(t[0] + (float) Math.cos(a) * d, t[1] + (float) Math.sin(a) * d, 12 * (1 - u) * (1 - k / 14f) + 1, fill);
        }
    }

    /** Bölüm bitince yanan yıldızlar sırayla birleşip takımyıldız olur. */
    private void drawConstellation(Canvas c) {
        float[][] s = sim.level.stars;
        float reach = (winAge - 0.2f) / 1.1f * (s.length - 1);
        line.setStrokeWidth(4);
        line.setColor(alpha(INK, 0.75f));
        for (int i = 0; i < s.length - 1 && reach > i; i++) {
            float u = Math.min(1, reach - i);
            c.drawLine(s[i][0], s[i][1], s[i][0] + (s[i + 1][0] - s[i][0]) * u, s[i][1] + (s[i + 1][1] - s[i][1]) * u, line);
        }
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
        int per = (int) Math.ceil(Math.max(n, 340) / (float) CHUNKS);
        // Çizerken çizginin başı da rahatça görünsün.
        float dim = sim.state == Sim.State.DRAWING ? 0.5f : 1;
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
                float f = 1 - dim * j / CHUNKS;
                line.setColor(pass < 3 ? alpha(LIGHTS[3], 0.11f * f) : alpha(INK, 0.15f + 0.85f * f));
                line.setStrokeWidth(pass < 3 ? (58 - 16 * pass) * f : 5 + 11 * f);
                c.drawPath(chunks[j], line);
            }
        }
        line.setStrokeCap(Paint.Cap.ROUND);
        if (sim.moving || sim.state == Sim.State.DRAWING) {
            float left = 1 - sim.strokeSteps() / (float) Sim.MAX_STEPS;
            if (sim.state == Sim.State.DRAWING && left < 0.4f) {
                // Kalan çizim hakkı
                line.setColor(LIGHTS[0]);
                line.setStrokeWidth(7);
                tmpRect.set(sim.x - 70, sim.y - 70, sim.x + 70, sim.y + 70);
                c.drawArc(tmpRect, -90, 360 * left / 0.4f, false, line);
            }
            drawGlow(c, sim.x, sim.y, 85, 3, 1);
            drawFlare(c, sim.x, sim.y, 46 + 5 * (float) Math.sin(time * 9), 0xFFE8F3FF);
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
        label(c, last ? "Galaksi aydınlandı" : "Harika!", w / 2f, y, 40 * dp, alpha(INK, a), light, w - 40 * dp);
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
        drawOrb(c, glows[light], x, y, r, a);
    }

    private void drawOrb(Canvas c, RadialGradient shader, float x, float y, float r, float a) {
        c.save();
        c.translate(x, y);
        c.scale(r, r);
        glow.setShader(shader);
        glow.setAlpha(Math.round(255 * a));
        c.drawCircle(0, 0, 1, glow);
        c.restore();
    }

    /** Dört kollu yıldız parıltısı. */
    private void drawFlare(Canvas c, float x, float y, float r, int color) {
        c.save();
        c.translate(x, y);
        c.scale(r, r);
        fill.setColor(color);
        c.drawPath(flare, fill);
        c.restore();
    }

    static int alpha(int color, float a) {
        int v = Math.round(255 * Math.max(0, Math.min(1, a)));
        return color & 0xFFFFFF | v << 24;
    }
}
