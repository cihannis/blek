package com.kivrim.oyun;

/** Bir bölümün değişmez tanımı. Koordinatlar {@link Sim#W} x {@link Sim#H} alanındadır, y aşağı doğru artar. */
public final class Level {
    /** Etap (0 = Merkür ... 7 = Neptün) ve etap içindeki sıra. */
    public int stage, index;
    public String tip = "";
    /** x, y, yarıçap, gidilen dx, dy, tur adımı (0: durağan) */
    public double[][] stars = {};
    /** x, y, yarıçap, çekim alanı yarıçapı (0: yok), dx, dy, tur adımı */
    public double[][] holes = {};
    /** x, y, genişlik, yükseklik, adım başına sürükleme vx, vy */
    public double[][] winds = {};
    /** Işığı yansıtan gök cisimleri: x, y, yarıçap */
    public double[][] moons = {};
    /** Işığı yansıtan buz çubukları: x1, y1, x2, y2 */
    public double[][] bars = {};
    /** Solucan deliği çiftleri: x1, y1, x2, y2, yarıçap */
    public double[][] portals = {};
    /** İpucu olarak gösterilen örnek çizim: x0, y0, x1, y1, ... */
    public double[] solution = {};

    /** Hareketli cismin k adım sonraki konumunun başlangıca uzaklık oranı: 0 -> 1 -> 0 ... */
    static double sway(double period, int k) {
        return period == 0 ? 0 : (1 - Math.cos(2 * Math.PI * k / period)) / 2;
    }
}
