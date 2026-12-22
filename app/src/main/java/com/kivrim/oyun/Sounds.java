package com.kivrim.oyun;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** Kısa ses efektleri. */
final class Sounds {
    private static final int[] NOTES = {R.raw.nota1, R.raw.nota2, R.raw.nota3, R.raw.nota4, R.raw.nota5};

    private final SoundPool pool;
    private final int[] notes = new int[NOTES.length];
    private final int launch, bounce, lose, hole, portal, win;
    boolean enabled = true;

    Sounds(Context context) {
        pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        for (int i = 0; i < NOTES.length; i++) notes[i] = pool.load(context, NOTES[i], 1);
        launch = pool.load(context, R.raw.birak, 1);
        bounce = pool.load(context, R.raw.sekme, 1);
        lose = pool.load(context, R.raw.sonus, 1);
        hole = pool.load(context, R.raw.karadelik, 1);
        portal = pool.load(context, R.raw.solucan, 1);
        win = pool.load(context, R.raw.zafer, 1);
    }

    void star(int litCount) { play(notes[(litCount - 1) % notes.length], 0.8f); }
    void launch() { play(launch, 0.35f); }
    void bounce() { play(bounce, 0.4f); }
    void lose() { play(lose, 0.6f); }
    void hole() { play(hole, 0.9f); }
    void portal() { play(portal, 0.5f); }
    void win() { play(win, 0.7f); }

    private void play(int id, float volume) {
        if (enabled) pool.play(id, volume, volume, 1, 0, 1f);
    }

    void release() { pool.release(); }
}
