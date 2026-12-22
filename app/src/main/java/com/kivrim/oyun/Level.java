package com.kivrim.oyun;

/** Bir bölümün değişmez tanımı. Koordinatlar {@link Sim#W} x {@link Sim#H} alanındadır, y aşağı doğru artar. */
public final class Level {
    public final String name;
    public final String tip;
    /** Her satır: x, y, yarıçap. */
    public final float[][] stars;
    /** Kara delikler: x, y, yarıçap ve isteğe bağlı çekim alanı yarıçapı. */
    public final float[][] holes;
    /** İpucu olarak gösterilen örnek çizim: x0, y0, x1, y1, ... */
    public final float[] solution;

    Level(String name, String tip, float[][] stars, float[][] holes, float[] solution) {
        this.name = name;
        this.tip = tip;
        this.stars = stars;
        this.holes = holes;
        this.solution = solution;
    }
}
