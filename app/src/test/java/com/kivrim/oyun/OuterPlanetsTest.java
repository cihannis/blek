package com.kivrim.oyun;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** Son dört etabın 200 bölümünü dokunarak oynar. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi")
public class OuterPlanetsTest extends Player {
    @Test public void jupiterdenNeptune() throws Exception {
        start();
        for (int i = 0; i < 4; i++) v.completed[i] = 50;
        tap(v.playBtn);
        playStages(4, 7);
        assertEquals("yolculuk bitti", GameView.Screen.MENU, v.screen);
        run(1);
        shot("6-menu-bitti");
    }
}
