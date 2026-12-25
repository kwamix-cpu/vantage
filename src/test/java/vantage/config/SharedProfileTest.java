package vantage.config;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import vantage.hud.Hud;

import static org.junit.jupiter.api.Assertions.*;

/** A profile that came with a code: it brings its settings and leaves what's yours alone. */
class SharedProfileTest {
    @Test void aSharedProfileKeepsWhatYouTyped() {
        Prefs.init();
        Hud.init();
        Settings.resetAll("");
        Hud.resetAllLayouts();
        Prefs.Tweaks.NICK.set("Me");
        Hud.CPS.enabled.set(!Hud.CPS.enabled.on());

        JsonObject shared = new JsonObject();
        shared.addProperty("app.accent", "#EC4899");
        shared.addProperty("hud.fps.x", 123);
        shared.addProperty("tweaks.nick", "Someone");
        shared.addProperty("staff.anything", true);
        shared.add("hud.fps.y", new JsonObject());
        JsonObject file = Settings.withShared(shared);

        assertEquals("#EC4899", file.get("app.accent").getAsString());
        assertEquals(123, file.get("hud.fps.x").getAsInt());
        assertEquals("Me", file.get("tweaks.nick").getAsString());
        assertFalse(file.has("staff.anything"));
        assertEquals(Hud.FPS.offY.defaultJson(), file.get("hud.fps.y"));
        assertEquals(Hud.CPS.enabled.defaultJson(), file.get(Hud.CPS.enabled.id), "what it doesn't mention is as Vantage ships");
        Settings.resetAll("");
        Hud.resetAllLayouts();
    }
}
