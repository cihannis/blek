package com.kivrim.oyun;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Random;

/** Bir kez hazırlanıp her karede yalnızca kopyalanan uzay görüntüleri. */
final class Space {
    static final int TOP = 0xFF04051A, BOTTOM = 0xFF140A30;
    /** Bulutsu renk çiftleri: gezegen sırasıyla, sonuncusu ana menü. */
    static final int[][] NEBULAE = {
        {0xFF9A7B62, 0xFF5B4BFF}, {0xFFE0A03A, 0xFFB0483A}, {0xFF1F8FD6, 0xFF12A594}, {0xFFD8482F, 0xFF7A2A90}, {0xFFE07A3A, 0xFFB03AA8},
        {0xFFC9A45A, 0xFF4A56C8}, {0xFF1FC0C9, 0xFF3A6BE0}, {0xFF2C4BE8, 0xFF7B3CFF}, {0xFF5B4BFF, 0xFFC04BD8},
    };
    /** Bulutsu yumuşak olduğundan düşük çözünürlükte üretilip büyütülür. */
    private static final int SHRINK = 3;

    private Space() {}

    static Bitmap nebula(int width, int height, int index, int palette) {
        int w = Math.max(1, width / SHRINK), h = Math.max(1, height / SHRINK);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, TOP, BOTTOM, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        int[] colors = NEBULAE[palette];
        Random r = new Random(31 + index * 17L);
        // Bulutlar, ekranı çapraz geçen kıvrımlı bir kuşak boyunca toplanır.
        double tilt = r.nextBoolean() ? 1 : -1, bend = r.nextDouble() * 6;
        for (int i = 0; i < 70; i++) {
            float u = r.nextFloat();
            float x = (float) (w * (0.5 + tilt * (u - 0.5) * 0.9 + 0.16 * Math.sin(u * 5 + bend) + 0.13 * r.nextGaussian()));
            float y = (float) (h * (u + 0.05 * r.nextGaussian()));
            float radius = w * (0.10f + 0.28f * r.nextFloat());
            boolean dark = i % 5 == 4;
            blob(c, p, x, y, dark ? radius * 0.6f : radius, dark ? TOP : colors[i % 2], dark ? 0.30f : 0.05f + 0.07f * r.nextFloat());
        }
        p.setShader(null);
        for (int i = 0; i < 260; i++) {
            float u = r.nextFloat();
            float x = (float) (w * (0.5 + tilt * (u - 0.5) * 0.9 + 0.16 * Math.sin(u * 5 + bend) + 0.2 * r.nextGaussian()));
            p.setColor(GameView.alpha(0xFFE6E4FF, 0.08f + 0.25f * r.nextFloat()));
            c.drawCircle(x, h * u, 0.3f + 0.4f * r.nextFloat(), p);
        }
        return b;
    }

    /** Üstten görünen iki kollu sarmal galaksi. */
    static Bitmap galaxy(int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(5);
        float m = size / 2f;
        blob(c, p, m, m, m, 0xFF6A4BFF, 0.35f);
        for (int i = 0; i < 90; i++) {
            float u = r.nextFloat();
            double a = angle(u, i % 2);
            blob(c, p, m + (float) Math.cos(a) * u * m * 0.8f, m + (float) Math.sin(a) * u * m * 0.8f,
                    m * 0.16f, i % 3 == 0 ? 0xFFE05BC8 : 0xFF5B7BFF, 0.22f * (1 - u * 0.6f));
        }
        p.setShader(null);
        for (int i = 0; i < 2600; i++) {
            float u = (float) Math.pow(r.nextFloat(), 0.8);
            double a = angle(u, i % 2) + 0.28 * r.nextGaussian(), d = u * m * 0.88 + m * 0.03 * r.nextGaussian();
            int color = u < 0.25f ? 0xFFFFE9C2 : i % 7 == 0 ? 0xFFFFA8E2 : 0xFFBFD4FF;
            p.setColor(GameView.alpha(color, (0.25f + 0.6f * r.nextFloat()) * (1.1f - u)));
            c.drawCircle(m + (float) (Math.cos(a) * d), m + (float) (Math.sin(a) * d), size * (0.0010f + 0.0024f * r.nextFloat()), p);
        }
        blob(c, p, m, m, m * 0.36f, 0xFFFFD79A, 0.85f);
        blob(c, p, m, m, m * 0.16f, 0xFFFFFFFF, 1f);
        return b;
    }

    private static double angle(float u, int arm) { return arm * Math.PI + 2.6 * Math.log(0.12 + u) * 1.35; }

    private static void blob(Canvas c, Paint p, float x, float y, float radius, int color, float a) {
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(x, y, radius, new int[] {GameView.alpha(color, a), GameView.alpha(color, a * 0.4f), GameView.alpha(color, 0)},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, radius, p);
    }
}
