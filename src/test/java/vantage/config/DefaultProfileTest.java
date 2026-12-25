package vantage.config;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import vantage.hud.Hud;

import static org.junit.jupiter.api.Assertions.*;

/** The owner's default profile: what goes in the file, and what a new player gets from it. */
class DefaultProfileTest {
    @Test void aNewPlayerGetsTheProfileAndNothingPersonal() {
        Prefs.init();
        Hud.init();
        Settings.resetAll("");
        Hud.resetAllLayouts();
        assertTrue(Settings.untouched());

        Prefs.Appearance.ACCENT.set(0xFFEC4899);
        Prefs.Tweaks.NICK.set("Someone");
        Hud.FPS.enabled.set(true);
        Hud.FPS.offX.set(123);
        Hud.FPS.anchor.set(4);
        assertFalse(Settings.untouched());
        JsonObject file = Settings.changes(Settings.snapshot());
        assertEquals(java.util.Set.of("app.accent", "hud.fps.enabled", "hud.fps.x", "hud.fps.anchor"), file.keySet());

        Settings.resetAll("");
        Hud.resetAllLayouts();
        Hud.CPS.enabled.set(true);   // not in the profile: as Vantage ships
        Settings.start(file);
        assertEquals(0xFFEC4899, Prefs.Appearance.ACCENT.argb());
        assertTrue(Hud.FPS.enabled.on());
        assertEquals(123, Hud.FPS.offX.i());
        assertEquals(4, Hud.FPS.anchor.i());
        assertFalse(Hud.CPS.enabled.on());
        assertEquals("", Prefs.Tweaks.NICK.get());

        file.addProperty("tweaks.nick", "Someone");
        file.addProperty("staff.anything", true);
        file.add("hud.fps.x", new JsonObject());   // nonsense is skipped
        Settings.start(file);
        assertEquals("", Prefs.Tweaks.NICK.get());
        assertTrue(Hud.FPS.offX.isDefault());
        Settings.resetAll("");
        Hud.resetAllLayouts();
    }

    @Test void resetLayoutGoesToTheOwnersPlaces() {
        Prefs.init();
        Hud.init();
        Hud.CPS.offX.set(77);
        Hud.FPS.offX.set(77);
        JsonObject layout = new JsonObject();
        layout.addProperty("hud.cps.x", 5);
        for (var m : java.util.List.of(Hud.CPS, Hud.FPS)) Settings.reset(m.offX, layout);
        assertEquals(5, Hud.CPS.offX.i());
        assertTrue(Hud.FPS.offX.isDefault());   // not in it: where it ships
        Settings.reset(Hud.CPS.offX, null);
        assertTrue(Hud.CPS.offX.isDefault());
    }
}
