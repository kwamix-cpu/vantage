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
