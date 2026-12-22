package com.kivrim.oyun;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** İlk dört etabın 200 bölümünü dokunarak oynar. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi")
public class InnerPlanetsTest extends Player {
    @Test public void merkurdenMarsa() throws Exception {
        start();
        shot("1-menu");
        tap(v.planets[1]);
        assertEquals("kilitli gezegen açılmamalı", GameView.Screen.MENU, v.screen);
        tap(v.playBtn);
        playStages(0, 3);
        assertEquals("etap bitince sıradaki gezegen", GameView.Screen.STAGE, v.screen);
        ctl.pause().stop().destroy();
        start();
        assertArrayEquals("ilerleme kaydedilmeli", new int[] {50, 50, 50, 50, 0, 0, 0, 0}, v.completed);
    }
}
