package vantage.hud;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HudEditorScreenTest {
    @Test void theModsButtonStaysOffTheCrosshairAndTheMods() {
        int y = HudEditorScreen.freeY(List.of(), 640, 360, 50);
        assertTrue(y + 24 < 180 - 8, "above the crosshair");
        // something right above the crosshair, where they'd go: below it then, or higher up
        HudModule.Box b = new HudModule.Box(280, 140, 80, 20);
        y = HudEditorScreen.freeY(List.of(b), 640, 360, 50);
        assertTrue(y + 24 < 140 || y - 58 > 188);
        // the whole screen taken: back to the middle
        assertEquals(190, HudEditorScreen.freeY(List.of(new HudModule.Box(0, 0, 640, 360)), 640, 360, 50));
    }
}
