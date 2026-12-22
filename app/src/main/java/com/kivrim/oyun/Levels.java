package com.kivrim.oyun;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Bölümler res/raw/bolumler.txt dosyasındadır; her satır bir bölümdür:
 * etap|yıldızlar|delikler|rüzgârlar|aylar|çubuklar|solucan delikleri|örnek çizim|ipucu yazısı
 * Cisimler ';', sayılar ',' ile ayrılır. Dosyayı tools/uretec/BolumUret.java üretir.
 */
public final class Levels {
    public static final String[] STAGES = {"Merkür", "Venüs", "Dünya", "Mars", "Jüpiter", "Satürn", "Uranüs", "Neptün"};
    public static final int PER_STAGE = 50;

    private Levels() {}

    /** @return [etap][sıra] */
    public static Level[][] read(InputStream in) throws IOException {
        List<List<Level>> stages = new ArrayList<>();
        for (int i = 0; i < STAGES.length; i++) stages.add(new ArrayList<Level>());
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            for (String line; (line = r.readLine()) != null; ) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                Level l = parse(line);
                l.index = stages.get(l.stage).size();
                stages.get(l.stage).add(l);
            }
        }
        Level[][] out = new Level[STAGES.length][];
        for (int i = 0; i < out.length; i++) out[i] = stages.get(i).toArray(new Level[0]);
        return out;
    }

    static Level parse(String line) {
        String[] f = line.split("\\|", -1);
        Level l = new Level();
        l.stage = Integer.parseInt(f[0]);
        l.stars = items(f[1], 6);
        l.holes = items(f[2], 7);
        l.winds = items(f[3], 6);
        l.moons = items(f[4], 3);
        l.bars = items(f[5], 4);
        l.portals = items(f[6], 5);
        l.solution = numbers(f[7], 0);
        l.tip = f[8];
        return l;
    }

    private static double[][] items(String s, int size) {
        if (s.isEmpty()) return new double[0][];
        String[] parts = s.split(";");
        double[][] out = new double[parts.length][];
        for (int i = 0; i < parts.length; i++) out[i] = numbers(parts[i], size);
        return out;
    }

    /** Eksik kalan sondaki değerler sıfırdır. */
    private static double[] numbers(String s, int size) {
        String[] parts = s.split(",");
        double[] out = new double[Math.max(size, parts.length)];
        for (int i = 0; i < parts.length; i++) out[i] = Double.parseDouble(parts[i]);
        return out;
    }
}
