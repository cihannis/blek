package com.kivrim.oyun;

/** Bir bölümün değişmez tanımı. Koordinatlar {@link Sim#W} x {@link Sim#H} alanındadır, y aşağı doğru artar. */
public final class Level {
    public final String name;
    public final String tip;
    /** Her satır: x, y, yarıçap. */
    public final float[][] lanterns;
    public final float[][] thorns;
    /** İpucu olarak gösterilen örnek çizim: x0, y0, x1, y1, ... */
    public final float[] solution;

    Level(String name, String tip, float[][] lanterns, float[][] thorns, float[] solution) {
        this.name = name;
        this.tip = tip;
        this.lanterns = lanterns;
        this.thorns = thorns;
        this.solution = solution;
    }
}
