package vantage.remote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UpdateRulesTest {
    private static JsonObject o(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    @Test void baseDropsTheMinecraftVersion() {
        assertEquals("1.3.15-beta.4", Updater.base("1.3.15-beta.4+26.2"));
        assertEquals("", Updater.base(null));
    }

    @Test void aPlannedReleaseWaitsForItsTime() {
        JsonObject u = o("{\"hold\":{\"v\":\"1.3.15\",\"at\":1000}}");
        assertTrue(Updater.notYet(u, "1.3.15", "x", 999));
        assertFalse(Updater.notYet(u, "1.3.15", "x", 1000));
        assertFalse(Updater.notYet(u, "1.3.16", "x", 999));
    }

    @Test void aSlowRolloutReachesAboutItsShareAndNobodyLosesItWhenItGrows() {
        JsonObject a = o("{\"pct\":{\"v\":\"1.3.15\",\"n\":25}}"), b = o("{\"pct\":{\"v\":\"1.3.15\",\"n\":50}}"), all = o("{\"pct\":{\"v\":\"1.3.15\",\"n\":100}}");
        int in = 0;
        for (int i = 0; i < 4000; i++) {
            String id = new UUID(i * 7919L, i * 104729L).toString();
            boolean first = !Updater.notYet(a, "1.3.15", id, 0);
            if (first) { in++; assertFalse(Updater.notYet(b, "1.3.15", id, 0)); }
            assertFalse(Updater.notYet(all, "1.3.15", id, 0));
        }
        assertTrue(in > 800 && in < 1200, "got " + in + " of 4000");
    }

    @Test void nothingSetMeansEveryoneGetsIt() { assertFalse(Updater.notYet(new JsonObject(), "1.3.15", "x", 0)); }
}
