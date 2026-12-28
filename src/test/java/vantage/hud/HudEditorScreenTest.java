package vantage.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HudEditorScreenTest {
    @Test void aModOnTheModsButtonCanBePickedUp() {
        HudModule.Box small = new HudModule.Box(140, 52, 50, 12), big = new HudModule.Box(50, 40, 300, 100);
        assertTrue(HudEditorScreen.onButton(105, 55, 100, 50, null));
        assertFalse(HudEditorScreen.onButton(99, 55, 100, 50, null));
        assertFalse(HudEditorScreen.onButton(166, 55, 100, 50, small), "the mod's");
        assertFalse(HudEditorScreen.onButton(105, 55, 100, 50, big), "the mod's");
        assertTrue(HudEditorScreen.onButton(166, 55, 100, 50, big), "the button can still be opened");
    }

    @Test void modsAndCosmeticsSitInTheMiddleTogetherAndHelpInTheCorner() {
        int mods = HudEditorScreen.modsX(481, true), end = HudEditorScreen.extraX(0, 481, true) + 24;
        assertEquals(481 - end, mods, "as much room left as right");
        assertEquals((480 - 132) / 2, HudEditorScreen.modsX(480, false), "alone it's in the middle itself");
        assertEquals(6, HudEditorScreen.extraX(1, 480, true));
        assertTrue(HudEditorScreen.extraX(2, 480, true) >= 6 + 24);
        assertEquals(270 - 24 - 6, HudEditorScreen.extraY(1, 270));
        assertEquals(HudEditorScreen.extraY(1, 270), HudEditorScreen.extraY(2, 270));
    }

    @Test void whoeverHasAModInItsOldCornerKeepsItStacked() {
        MemoryHud m = Hud.MEMORY;
        assertTrue(m.autoPlaced());
        m.anchor.set(8);
        m.offX.set(-6);
        m.offY.set(-6);
        assertTrue(m.autoPlaced());
        m.offY.set(-7);
        assertFalse(m.autoPlaced());
        m.resetLayout();
    }
}
