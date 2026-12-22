package com.kivrim.oyun;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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

import java.io.IOException;
import java.util.Collections;
import java.util.Random;

/** Menüyü ve oyunu çizer, dokunuşları {@link Sim}'e iletir. */
final class GameView extends View implements Sim.Listener {
    enum Screen { MENU, STAGE, GAME }

    private static final float W = (float) Sim.W;
    private static final int BG_TOP = Space.TOP;
    private static final int INK = 0xFFFFF4D6, MUTED = 0xFFA9A8CF, HOLE = 0xFFFF6A3D, PORTAL = 0xFF5FF5DC, ICE = 0xFFA9E8FF, WIND = 0xFFF1CF8A;
    private static final int[] LIGHTS = {0xFFFFC24B, 0xFFFF8F6B, 0xFF6FE3B4, 0xFF7CC8FF, 0xFFC79BFF};
    /** İpucu düğmesinin çıkması için gereken başarısız deneme. */
    static final int HINT_AFTER = 1;
    private static final float WIN_PANEL_DELAY = 1.9f;
    private static final int CHUNKS = 18;
    private static final int COLUMNS = 5;
    /** Sonraki gezegenin açılması için bir gezegende bitirilmesi gereken bölüm. */
    static final int TO_UNLOCK = 25;
    /** Kayıt: her etap için "etap0".."etap7" = tamamlanan bölüm sayısı. */
    private static final String PROGRESS = "etap";
    private static final int[] PLANETS = {R.raw.gezegen0, R.raw.gezegen1, R.raw.gezegen2, R.raw.gezegen3,
            R.raw.gezegen4, R.raw.gezegen5, R.raw.gezegen6, R.raw.gezegen7};
    private static final String[] ABOUT = {"Güneşe en yakın durak", "Fırtınalar ışığı sürükler", "Ay ışığı yansıtır",
            "Yıldızlar yerinde durmaz", "Dev çekim yolları büker", "Buz halkaları ışığı sektirir",
            "Solucan delikleri uzayı kısaltır", "Kara delikler gezinir"};

    private final Sounds sounds;
    private final SharedPreferences prefs;
    private final float dp;

    Screen screen = Screen.MENU;
    final Level[][] stages;
    /** Açık olan etap ve içindeki bölüm. */
    int stage, levelIndex;
    Sim sim;
    int attempts, losses;
    /** Son denemenin sonucu; yeni çizim yola çıkana kadar üstte gösterilir. */
    String result;
    boolean hintOn;
    /** Her etapta tamamlanan bölüm sayısı; bir sonraki bölümün kilidini açar. */
    final int[] completed = new int[Levels.STAGES.length];

    // Yerleşim
    float scale = 1, offX, offY;
    private int insetTop, insetBottom, width, height;
    final RectF backBtn = new RectF(), hintBtn = new RectF(), soundBtn = new RectF(), playBtn = new RectF();
    final RectF nextBtn = new RectF(), againBtn = new RectF();
    final RectF[] cards = new RectF[Levels.PER_STAGE], planets = new RectF[Levels.STAGES.length];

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
    private final Bitmap[] globes = new Bitmap[PLANETS.length];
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
    private final DashPathEffect railDash = new DashPathEffect(new float[] {14, 14}, 0);
    private final RadialGradient moonShade = new RadialGradient(-0.35f, -0.4f, 1.5f,
            new int[] {0xFFF4F4F8, 0xFFB4B6C6, 0xFF4A4C66}, new float[] {0, 0.45f, 1}, Shader.TileMode.CLAMP);
    private final DashPathEffect dash = new DashPathEffect(new float[] {4, 22}, 0);
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    GameView(Context context, Sounds sounds, SharedPreferences prefs) {
        super(context);
        this.sounds = sounds;
        this.prefs = prefs;
        dp = getResources().getDisplayMetrics().density;
        try {
            stages = Levels.read(getResources().openRawResource(R.raw.bolumler));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        for (int i = 0; i < completed.length; i++) completed[i] = Math.min(prefs.getInt(PROGRESS + i, 0), Levels.PER_STAGE);
        // Etaplardan önceki sürümün ilk 16 bölümü Merkür'ün başında duruyor.
        completed[0] = Math.max(completed[0], Math.min(16, prefs.getInt("tamamlanan2", 0)));
        stage = prefs.getInt("son", 0);
        for (int i = 0; i < globes.length; i++) globes[i] = BitmapFactory.decodeResource(getResources(), PLANETS[i]);
        sounds.enabled = prefs.getBoolean("ses", true);
        for (int i = 0; i < cards.length; i++) cards[i] = new RectF();
        for (int i = 0; i < planets.length; i++) planets[i] = new RectF();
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

    /** Menüdeki büyük düğmenin açacağı bölüm (etap * 50 + sıra): son oynanan gezegenden başlayarak ilk bitmemiş olan. */
    int nextLevel() {
        for (int k = 0; k < completed.length; k++) {
            int s = (stage + k) % completed.length;
            if (completed[s] < Levels.PER_STAGE && stageOpen(s)) return s * Levels.PER_STAGE + completed[s];
        }
        return 0;
    }

    boolean stageOpen(int s) { return s == 0 || completed[s] > 0 || completed[s - 1] >= TO_UNLOCK; }

    boolean unlocked(int index) { return index <= completed[stage]; }

    void openStage(int s) {
        stage = s;
        show(Screen.STAGE);
    }

    void openLevel(int s, int index) {
        stage = s;
        levelIndex = index;
        prefs.edit().putInt("son", s).apply();
        sim = new Sim(stages[s][index], this);
        litAge = new float[sim.lit.length];
        attempts = losses = 0;
        result = null;
        hasLast = false;
        pointerId = -1;
        hitHole = -1;
        java.util.Arrays.fill(life, 0);
        double[] p = sim.level.solution;
        hint.rewind();
        hint.moveTo((float) p[0], (float) p[1]);
        for (int i = 2; i < p.length; i += 2) hint.lineTo((float) p[i], (float) p[i + 1]);
        setHint(s == 0 && index == 0 && completed[0] == 0);
        show(Screen.GAME);
    }

    private void openNext() {
        if (levelIndex + 1 < Levels.PER_STAGE) openLevel(stage, levelIndex + 1);
        else if (stage + 1 < stages.length) openStage(stage + 1);
        else show(Screen.MENU);
    }

    private void setHint(boolean on) {
        hintOn = on;
        hintAge = 0;
    }

    /** Menünün ve her bölümün bulutsusu ayrıdır, renkleri gezegene uyar; yalnızca değişince yeniden üretilir. */
    private void paintSky() {
        int index = screen == Screen.MENU ? 0 : 1 + stage * 100 + (screen == Screen.STAGE ? 99 : levelIndex);
        if (width == 0 || index == skyIndex) return;
        skyIndex = index;
        sky = Space.nebula(width, height, index, screen == Screen.MENU ? 8 : stage);
    }

    private void show(Screen s) {
        screen = s;
        screenAge = 0;
        paintSky();
    }

    /** @return geri tuşu oyun içinde kullanıldıysa true */
    boolean goBack() {
        if (screen == Screen.MENU) return false;
        if (screen == Screen.STAGE) {
            show(Screen.MENU);
            return true;
        }
        sim.reset();
        pointerId = -1;
        show(Screen.STAGE);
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
        burst((float) sim.starX(index), (float) sim.starY(index), (float) sim.level.stars[index][2], LIGHTS[index % LIGHTS.length], 16);
        sounds.star(litCount);
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override public void onBounce(double x, double y, boolean wall) {
        if (wall) {
            wallFlash = 1;
            wallY = (float) y;
            wallRight = x > Sim.W / 2;
        } else {
            burst((float) x, (float) y, 4, 0xFFE6F4FF, 8);
        }
        sounds.bounce();
    }

    @Override public void onPortal(double x, double y) {
        burst((float) x, (float) y, 10, PORTAL, 12);
        sounds.portal();
    }

    @Override public void onWin() {
        winAge = 0;
        hintOn = false;
        if (levelIndex + 1 > completed[stage]) {
            completed[stage] = levelIndex + 1;
            prefs.edit().putInt(PROGRESS + stage, completed[stage]).apply();
        }
        sounds.win();
    }

    @Override public void onLost(int hole) {
        lostAge = 0;
        hitHole = hole;
        losses++;
        result = hole >= 0 ? "Kara delik ışığı yuttu, etrafından dolan"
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
                int next = nextLevel();
                openLevel(next / Levels.PER_STAGE, next % Levels.PER_STAGE);
                return;
            }
            for (int i = 0; i < planets.length; i++) {
                if (planets[i].contains(x, y) && stageOpen(i)) {
                    openStage(i);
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
        } else if (screen == Screen.STAGE) {
            for (int i = 0; i < cards.length; i++) {
                if (cards[i].contains(x, y) && unlocked(i)) {
                    openLevel(stage, i);
                    return;
                }
            }
        } else if (winPanel()) {
            if (nextBtn.contains(x, y)) {
                openNext();
            } else if (againBtn.contains(x, y)) {
                openLevel(stage, levelIndex);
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
        scale = (float) Math.min(w / Sim.W, usable / Sim.H);
        offX = (float) (w - Sim.W * scale) / 2;
        float spare = (float) (usable - Sim.H * scale);
        // Boşluk önce üst çubuğa, kalanı iki yana paylaştırılır.
        offY = insetTop + Math.min(spare, Math.max(spare / 2, 40 * dp));

        float b = 52 * dp, top = insetTop + 6 * dp;
        backBtn.set(6 * dp, top, 6 * dp + b, top + b);
        hintBtn.set(w - 6 * dp - b, top, w - 6 * dp, top + b);

        float gw = Math.min(w - 32 * dp, 440 * dp), playY = insetTop + usable * 0.31f, foot = h - insetBottom - 56 * dp;
        playBtn.set((w - gw) / 2 + 8 * dp, playY, (w + gw) / 2 - 8 * dp, playY + Math.min(56 * dp, usable * 0.08f));
        soundBtn.set(w / 2f - 70 * dp, foot, w / 2f + 70 * dp, foot + 44 * dp);
        float planetY = playBtn.bottom + 12 * dp, planetH = Math.min((foot - 4 * dp - planetY) / 4, 130 * dp);
        for (int i = 0; i < planets.length; i++) {
            float left = (w - gw) / 2 + i % 2 * gw / 2;
            planets[i].set(left, planetY + i / 2 * planetH, left + gw / 2, planetY + (i / 2 + 1) * planetH);
        }
        float gridY = insetTop + usable * 0.27f, cell = gw / COLUMNS;
        float rowH = Math.min(cell, (h - insetBottom - 16 * dp - gridY) / (cards.length / COLUMNS));
        for (int i = 0; i < cards.length; i++) {
            float left = (w - gw) / 2 + i % COLUMNS * cell;
            cards[i].set(left, gridY + i / COLUMNS * rowH, left + cell, gridY + (i / COLUMNS + 1) * rowH);
        }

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
            spark((float) sim.x, (float) sim.y, (random.nextFloat() - 0.5f) * 70, (random.nextFloat() - 0.5f) * 70, 0.35f + random.nextFloat() * 0.4f, 0xFFCFE4FF);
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
        else if (screen == Screen.STAGE) drawStage(c, w);
        else drawGame(c, w, h);
        float veil = 1 - screenAge / 0.3f;
        if (veil > 0) c.drawColor(alpha(BG_TOP, veil));
    }

    private void drawMenu(Canvas c, int w) {
        float cx = w / 2f, room = playBtn.top - insetTop, titleY = playBtn.top - Math.min(66 * dp, room * 0.27f);
        float r0 = Math.min(Math.min(w * 0.44f, 165 * dp), room * 0.62f), gy = titleY - Math.min(88 * dp, room * 0.37f);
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

        label(c, "Kıvrım", cx, titleY, Math.min(48 * dp, room * 0.2f), INK, light, w);
        label(c, "Işığı çiz, yıldızları uyandır", cx, titleY + Math.min(30 * dp, room * 0.13f), 16 * dp, MUTED, null, w - 32 * dp);

        int next = nextLevel(), total = 0;
        for (int n : completed) total += n;
        fill.setColor(LIGHTS[0]);
        c.drawRoundRect(playBtn, 28 * dp, 28 * dp, fill);
        String play = total == 0 ? "Başla" : total == Levels.PER_STAGE * stages.length ? "Baştan oyna"
                : "Devam et: " + Levels.STAGES[next / Levels.PER_STAGE] + " " + (next % Levels.PER_STAGE + 1);
        label(c, play, cx, playBtn.centerY() + 6 * dp, 18 * dp, BG_TOP, medium, playBtn.width() - 24 * dp);

        for (int i = 0; i < planets.length; i++) {
            RectF r = planets[i];
            boolean open = stageOpen(i);
            float size = Math.min(r.height() * 0.86f, r.width() * 0.46f), x = r.left + size * 0.56f, y = r.centerY();
            drawGlobe(c, i, x, y, size / 2, open ? 1 : 0.28f);
            float tx = r.left + size * 1.12f, tw = r.right - tx - 4 * dp;
            text.setTextAlign(Paint.Align.LEFT);
            write(c, Levels.STAGES[i], tx, y - 1 * dp, 17 * dp, open ? INK : alpha(MUTED, 0.7f), medium, tw);
            write(c, open ? completed[i] + "/" + Levels.PER_STAGE : Levels.STAGES[i - 1] + " " + TO_UNLOCK + " ile açılır",
                    tx, y + 17 * dp, 13 * dp, alpha(MUTED, open ? 1 : 0.7f), null, tw);
            if (!open) continue;
            line.setStrokeWidth(3 * dp);
            line.setColor(alpha(MUTED, 0.25f));
            c.drawLine(tx + 1.5f * dp, y + 27 * dp, tx + tw - 8 * dp, y + 27 * dp, line);
            if (completed[i] == 0) continue;
            line.setColor(LIGHTS[i % LIGHTS.length]);
            c.drawLine(tx + 1.5f * dp, y + 27 * dp, tx + 1.5f * dp + (tw - 9.5f * dp) * completed[i] / Levels.PER_STAGE, y + 27 * dp, line);
        }
        label(c, sounds.enabled ? "Ses: Açık" : "Ses: Kapalı", cx, soundBtn.centerY() + 6 * dp, 16 * dp, INK, null, w);
    }

    /** Gezegenin görseli; r, görselin yarı genişliğidir. */
    private void drawGlobe(Canvas c, int i, float x, float y, float r, float a) {
        if (i == 5) r *= 1.15f; // Satürn'ün küresi halkaya yer bırakmak için küçüktür.
        tmpRect.set(x - r, y - r, x + r, y + r);
        bitmap.setAlpha(Math.round(255 * a));
        c.drawBitmap(globes[i], null, tmpRect, bitmap);
        bitmap.setAlpha(255);
    }

    /** Bir gezegenin 50 bölümü. */
    private void drawStage(Canvas c, int w) {
        float room = cards[0].top - insetTop, cx = w / 2f, size = Math.min(room * 0.56f, 170 * dp);
        drawGlobe(c, stage, cx, insetTop + room * 0.36f, size / 2, 1);
        label(c, Levels.STAGES[stage], cx, insetTop + room * 0.79f, Math.min(30 * dp, room * 0.15f), INK, light, w);
        label(c, ABOUT[stage], cx, insetTop + room * 0.91f, Math.min(15 * dp, room * 0.085f), MUTED, null, w - 32 * dp);
        drawBack(c);
        for (int i = 0; i < cards.length; i++) {
            RectF r = cards[i];
            boolean open = unlocked(i), done = i < completed[stage];
            int col = LIGHTS[i / COLUMNS % LIGHTS.length];
            float x = r.centerX(), y = r.centerY(), rad = Math.min(r.width(), r.height()) * 0.38f;
            fill.setColor(done ? col : alpha(col, open ? 0.25f : 0.06f));
            c.drawCircle(x, y, rad, fill);
            if (!done) {
                line.setColor(alpha(col, open ? 1 : 0.3f));
                line.setStrokeWidth((open ? 2.5f : 1.5f) * dp);
                c.drawCircle(x, y, rad, line);
            }
            float ts = Math.min(17 * dp, rad * 0.95f);
            label(c, String.valueOf(i + 1), x, y + ts * 0.36f, ts, done ? BG_TOP : open ? INK : alpha(MUTED, 0.6f), medium, r.width());
        }
    }

    private void drawGame(Canvas c, int w, int h) {
        // Etabın gezegeni ufukta, çizimi bastırmayacak kadar sönük durur.
        float gr = w * (stage == 5 ? 0.85f : 0.62f);
        drawGlobe(c, stage, w * (levelIndex % 2 == 0 ? 0.86f : 0.14f), h - gr * 0.12f, gr, 0.3f);
        c.save();
        c.translate(offX, offY);
        c.scale(scale, scale);
        drawWalls(c, h);
        Level lv = sim.level;
        if (sim.state == Sim.State.WON) drawConstellation(c);
        for (double[] q : lv.winds) drawWind(c, q);
        for (double[] q : lv.portals) {
            drawPortal(c, (float) q[0], (float) q[1], (float) q[4], 1);
            drawPortal(c, (float) q[2], (float) q[3], (float) q[4], -1);
        }
        for (double[] q : lv.moons) drawMoon(c, (float) q[0], (float) q[1], (float) q[2]);
        for (double[] q : lv.bars) drawBar(c, (float) q[0], (float) q[1], (float) q[2], (float) q[3]);
        for (double[] q : lv.holes) drawRail(c, q, q[4], q[5], q[6], HOLE);
        for (int i = 0; i < lv.stars.length; i++) drawRail(c, lv.stars[i], lv.stars[i][3], lv.stars[i][4], lv.stars[i][5], LIGHTS[i % LIGHTS.length]);
        for (int i = 0; i < lv.holes.length; i++) drawHole(c, i);
        for (int i = 0; i < lv.stars.length; i++) drawStar(c, i);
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

    /** Rüzgâr kuşağı: estiği yöne akan çizgiler; hızlı akan çizgi güçlü rüzgâr demektir. */
    private void drawWind(Canvas c, double[] q) {
        float x = (float) q[0], y = (float) q[1], w = (float) q[2], h = (float) q[3], v = (float) q[4], dir = Math.signum(v);
        fill.setColor(alpha(WIND, 0.09f));
        c.drawRect(x, y, x + w, y + h, fill);
        c.save();
        c.clipRect(x, y, x + w, y + h);
        line.setStrokeWidth(4);
        int n = Math.round(w * h / 22000);
        for (int k = 0; k < n; k++) {
            float seed = k * 0.618f % 1, speed = Math.abs(v) * 110 * (0.8f + 0.4f * seed), len = 60 + 50 * Math.abs(v);
            float u = (seed * 7 + time * speed / (w + len)) % 1, py = y + h * (k + 0.5f) / n + 9 * (float) Math.sin(time * 1.3f + k);
            float head = dir > 0 ? x + u * (w + len) : x + w - u * (w + len);
            line.setColor(alpha(WIND, 0.6f * (float) Math.sin(u * Math.PI)));
            c.drawLine(head - dir * len, py, head, py, line);
            c.drawLine(head - dir * 14, py - 10, head, py, line);
            c.drawLine(head - dir * 14, py + 10, head, py, line);
        }
        c.restore();
    }

    private static final float[] CRATERS = {-0.35f, -0.3f, 0.22f, 0.3f, -0.1f, 0.15f, -0.05f, 0.42f, 0.26f, 0.45f, 0.45f, 0.12f, -0.55f, 0.25f, 0.13f, 0.1f, -0.65f, 0.12f};

    private void drawMoon(Canvas c, float x, float y, float r) {
        drawOrb(c, moonShade, x, y, r, 1);
        for (int k = 0; k < CRATERS.length; k += 3) {
            fill.setColor(0x26202438);
            c.drawCircle(x + CRATERS[k] * r, y + CRATERS[k + 1] * r, CRATERS[k + 2] * r, fill);
        }
        line.setColor(0xB0F2F4FF);
        line.setStrokeWidth(4);
        c.drawCircle(x, y, r, line);
    }

    private void drawBar(Canvas c, float x1, float y1, float x2, float y2) {
        float r = (float) Sim.BAR_R;
        line.setColor(alpha(ICE, 0.2f));
        line.setStrokeWidth(r * 4);
        c.drawLine(x1, y1, x2, y2, line);
        line.setColor(ICE);
        line.setStrokeWidth(r * 2);
        c.drawLine(x1, y1, x2, y2, line);
        line.setColor(Color.WHITE);
        line.setStrokeWidth(r * 0.6f);
        c.drawLine(x1, y1, x2, y2, line);
    }

    /** Solucan deliğinin bir ucu: içe doğru dönen yaylar. */
    private void drawPortal(Canvas c, float x, float y, float r, int dir) {
        fill.setColor(0xC0020814);
        c.drawCircle(x, y, r, fill);
        for (int k = 0; k < 4; k++) {
            float q = r * (1 - k * 0.22f), turn = dir * time * (60 + 50 * k) + k * 50;
            line.setStrokeWidth(7 - 1.3f * k);
            line.setColor(alpha(PORTAL, 1 - k * 0.2f));
            tmpRect.set(x - q, y - q, x + q, y + q);
            for (int j = 0; j < 3; j++) c.drawArc(tmpRect, turn + j * 120, 85, false, line);
        }
        line.setStrokeWidth(22);
        line.setColor(alpha(PORTAL, 0.14f + 0.06f * (float) Math.sin(time * 3)));
        c.drawCircle(x, y, r + 6, line);
    }

    /** Hareketli cismin gidip geleceği yol. */
    private void drawRail(Canvas c, double[] q, double dx, double dy, double period, int color) {
        if (period == 0) return;
        float x = (float) q[0], y = (float) q[1], ex = x + (float) dx, ey = y + (float) dy;
        line.setPathEffect(railDash);
        line.setStrokeWidth(5);
        line.setColor(alpha(color, 0.5f));
        c.drawLine(x, y, ex, ey, line);
        line.setPathEffect(null);
        fill.setColor(alpha(color, 0.7f));
        c.drawCircle(ex, ey, 10, fill);
    }

    private void drawWalls(Canvas c, int h) {
        float top = -offY / scale, bottom = (h - offY) / scale;
        line.setStrokeWidth(4);
        line.setColor(alpha(MUTED, 0.28f));
        c.drawLine(2, top, 2, bottom, line);
        c.drawLine(W - 2, top, W - 2, bottom, line);
        if (wallFlash > 0) {
            float x = wallRight ? W - 4 : 4, len = 60 + 160 * (1 - wallFlash);
            line.setStrokeWidth(10);
            line.setColor(alpha(INK, wallFlash));
            c.drawLine(x, wallY - len, x, wallY + len, line);
        }
    }

    private void drawStar(Canvas c, int i) {
        int ci = i % LIGHTS.length, col = LIGHTS[ci];
        float sx = (float) sim.starX(i), sy = (float) sim.starY(i), r = (float) sim.level.stars[i][2];
        if (sim.lit[i]) {
            float a = litAge[i], pop = 1 + 0.25f * (float) (Math.exp(-5 * a) * Math.cos(14 * a));
            float grow = Math.min(1, a * 5), twinkle = 1 + 0.07f * (float) Math.sin(time * 3 + i * 2);
            drawGlow(c, sx, sy, r * 2.6f, ci, 1);
            drawFlare(c, sx, sy, r * 2.1f * grow * twinkle, alpha(col, 0.8f));
            drawOrb(c, cores[ci], sx, sy, r * 0.85f * pop, 1);
            if (a < 0.7f) {
                line.setColor(alpha(col, 1 - a / 0.7f));
                line.setStrokeWidth(6 * (1 - a / 0.7f) + 1);
                c.drawCircle(sx, sy, r * (1 + 2.2f * a), line);
            }
        } else {
            // Uyuyan yıldız: dokunma alanını gösteren halka ve ortasında sönük bir pırıltı.
            float breathe = 0.5f + 0.5f * (float) Math.sin(time * 1.8f + i * 1.3f);
            drawGlow(c, sx, sy, r, ci, 0.30f + 0.15f * breathe);
            line.setColor(alpha(col, 0.9f));
            line.setStrokeWidth(4.5f);
            c.drawCircle(sx, sy, r - 2.25f, line);
            drawFlare(c, sx, sy, r * (0.42f + 0.1f * breathe), alpha(col, 0.9f));
        }
    }

    /** Kara delik: ışıklı toplanma diski, foton halkası ve içe akan toz. */
    private void drawHole(Canvas c, int i) {
        double[] t = sim.level.holes[i];
        float hx = (float) sim.holeX(i), hy = (float) sim.holeY(i), r = (float) t[2], field = (float) t[3];
        boolean fed = i == hitHole && sim.state == Sim.State.LOST && lostAge < 0.7f;
        float pulse = fed ? (float) Math.sin(lostAge / 0.7f * Math.PI) : 0;
        if (field > 0) {
            // Çekim alanı: merkeze doğru daralan halkalar
            fill.setColor(alpha(0xFF8A4BFF, 0.07f));
            c.drawCircle(hx, hy, field, fill);
            line.setStrokeWidth(3);
            for (int k = 0; k < 3; k++) {
                float u = (time * 0.22f + k / 3f) % 1;
                line.setColor(alpha(0xFFB79BFF, 0.55f * (float) Math.sin(u * Math.PI)));
                c.drawCircle(hx, hy, field + (r * 1.3f - field) * u, line);
            }
        }
        c.save();
        c.translate(hx, hy);
        c.scale(r * (1 + 0.12f * pulse), r * (1 + 0.12f * pulse));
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
        if (fed && lostAge < 0.55f) drawSwallowed(c, hx, hy, r);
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
    private void drawSwallowed(Canvas c, float hx, float hy, float r) {
        double a0 = Math.atan2(sim.y - hy, sim.x - hx);
        for (int k = 0; k < 10; k++) {
            float u = lostAge / 0.55f - k * 0.035f;
            if (u < 0) break;
            double a = a0 + u * u * 9;
            float d = r * (1 - u);
            fill.setColor(alpha(INK, (1 - k / 10f) * (1 - u * 0.5f)));
            c.drawCircle(hx + (float) Math.cos(a) * d, hy + (float) Math.sin(a) * d, 12 * (1 - u) * (1 - k / 14f) + 1, fill);
        }
    }

    /** Bölüm bitince yanan yıldızlar sırayla birleşip takımyıldız olur. */
    private void drawConstellation(Canvas c) {
        int n = sim.lit.length;
        float reach = (winAge - 0.2f) / 1.1f * (n - 1);
        line.setStrokeWidth(4);
        line.setColor(alpha(INK, 0.75f));
        for (int i = 0; i < n - 1 && reach > i; i++) {
            float u = Math.min(1, reach - i), x = (float) sim.starX(i), y = (float) sim.starY(i);
            c.drawLine(x, y, x + ((float) sim.starX(i + 1) - x) * u, y + ((float) sim.starY(i + 1) - y) * u, line);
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
        double[] s = sim.level.solution;
        float u = hintAge % 2.2f / 1.4f;
        if (u > 1) return;
        float f = u * (s.length / 2 - 1);
        int k = Math.min((int) f, s.length / 2 - 2);
        f -= k;
        float x = (float) (s[2 * k] + (s[2 * k + 2] - s[2 * k]) * f), y = (float) (s[2 * k + 1] + (s[2 * k + 3] - s[2 * k + 1]) * f);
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
                if (k == start || sim.jump[i]) p.moveTo(sim.tx[i], sim.ty[i]);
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
            float hx = (float) sim.x, hy = (float) sim.y, left = 1 - sim.strokeSteps() / (float) Sim.MAX_STEPS;
            if (sim.state == Sim.State.DRAWING && left < 0.4f) {
                // Kalan çizim hakkı
                line.setColor(LIGHTS[0]);
                line.setStrokeWidth(7);
                tmpRect.set(hx - 70, hy - 70, hx + 70, hy + 70);
                c.drawArc(tmpRect, -90, 360 * left / 0.4f, false, line);
            }
            drawGlow(c, hx, hy, 85, 3, 1);
            drawFlare(c, hx, hy, 46 + 5 * (float) Math.sin(time * 9), 0xFFE8F3FF);
            fill.setColor(Color.WHITE);
            c.drawCircle(hx, hy, 13, fill);
        }
    }

    private void drawBack(Canvas c) {
        float cy = backBtn.centerY(), cx = backBtn.centerX();
        line.setColor(INK);
        line.setStrokeWidth(2.5f * dp);
        tmp.rewind();
        tmp.moveTo(cx + 4 * dp, cy - 9 * dp);
        tmp.lineTo(cx - 5 * dp, cy);
        tmp.lineTo(cx + 4 * dp, cy + 9 * dp);
        c.drawPath(tmp, line);
    }

    private void drawHud(Canvas c, int w) {
        drawBack(c);
        float cy = backBtn.centerY();
        label(c, Levels.STAGES[stage] + " · " + (levelIndex + 1), w / 2f, cy + 1 * dp, 18 * dp, INK, medium, w / 2f);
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
        boolean stageDone = levelIndex + 1 == Levels.PER_STAGE, last = stageDone && stage + 1 == stages.length;
        if (stageDone) drawGlobe(c, stage, w / 2f, nextBtn.top * 0.42f, Math.min(w * 0.3f, nextBtn.top * 0.25f), a);
        float y = nextBtn.top - 96 * dp;
        label(c, last ? "Güneş Sistemi aydınlandı" : stageDone ? Levels.STAGES[stage] + " tamamlandı" : "Harika!", w / 2f, y, 40 * dp, alpha(INK, a), light, w - 40 * dp);
        String sub = attempts == 1 ? "İlk denemede başardın" : attempts + " denemede başardın";
        label(c, last ? "Yolculuğun sonuna geldin · " + sub.toLowerCase(new java.util.Locale("tr")) : sub,
                w / 2f, y + 36 * dp, 16 * dp, alpha(MUTED, a), null, w - 40 * dp);
        fill.setColor(alpha(LIGHTS[0], a));
        c.drawRoundRect(nextBtn, 28 * dp, 28 * dp, fill);
        label(c, last ? "Menüye dön" : stageDone ? "Sonraki durak: " + Levels.STAGES[stage + 1] : "Sonraki bölüm", w / 2f, nextBtn.centerY() + 6 * dp, 18 * dp, alpha(BG_TOP, a), medium, w);
        label(c, "Tekrar oyna", w / 2f, againBtn.centerY() + 6 * dp, 17 * dp, alpha(INK, a), null, w);
        // Geri düğmesi panelin üstünde de görünür kalsın.
        drawHud(c, w);
    }

    // ---- Çizim yardımcıları ----

    private void label(Canvas c, String s, float x, float y, float size, int color, Typeface face, float maxWidth) {
        text.setTextAlign(Paint.Align.CENTER);
        write(c, s, x, y, size, color, face, maxWidth);
    }

    private void write(Canvas c, String s, float x, float y, float size, int color, Typeface face, float maxWidth) {
        text.setTypeface(face == null ? Typeface.DEFAULT : face);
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
