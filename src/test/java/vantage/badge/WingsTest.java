package vantage.badge;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wings: what a design becomes, how they flap, and their pictures. */
class WingsTest {
    private static Wings.Design design(String w) { return Wings.Design.of(JsonParser.parseString("{\"w\":" + w + "}").getAsJsonObject()); }

    @Test void nothingSetIsHowTheyWereMade() {
        assertEquals(new Wings.Design(new Wings.Paint("rose", 0, 100, 100), 100, 100, 100, 100, 10, 0, 100, false), Wings.Design.PLAIN);
        assertEquals(Wings.Design.PLAIN, design("{}"));
    }

    @Test void settingsStayInTheirRange() {
        Wings.Design d = design("{\"look\":\"dragon\",\"speed\":9999,\"size\":1,\"up\":-3,\"hue\":360,\"sweep\":-5}");
        assertEquals("rose", d.paint().look());
        assertEquals(300, d.speed());
        assertEquals(50, d.size());
        assertEquals(-3, d.up());
        assertEquals(0, d.paint().hue());
        assertEquals(0, d.sweep());
    }

    @Test void theyFlapUpAndDown() {
        float most = -99, least = 99;
        for (int t = 0; t < 40; t++) { float f = Wings.Design.PLAIN.flapAt(t); most = Math.max(most, f); least = Math.min(least, f); }
        assertEquals(56, most, 0.5);
        assertEquals(-38, least, 0.5);
        assertEquals(Wings.Design.PLAIN.flapAt(3), Wings.Design.PLAIN.flapAt(43), 0.01, "2 seconds for a whole one");
        assertTrue(Wings.Design.PLAIN.foldAt(0) > 55, "tips bent on the way up");
        assertTrue(Wings.Design.PLAIN.foldAt(20) < -15, "and stretched out on the way down");
        Wings.Design still = design("{\"speed\":0}");
        assertEquals(still.flapAt(0), still.flapAt(777), 0);
    }

    @Test void coloursTurnAndKeepGrey() {
        assertEquals(0x00FF00, Wings.recolor(0xFF0000, new Wings.Paint("rose", 120, 100, 100)));
        assertEquals(0x808080, Wings.recolor(0x808080, new Wings.Paint("rose", 200, 150, 100)));
        assertEquals(0x4C4C4C, Wings.recolor(0xFF0000, new Wings.Paint("rose", 0, 0, 100)));
    }

    @Test void everyPictureHasALeftWingWhereItsDrawnFrom() {
        for (String look : Wings.LOOKS) {
            int[] px = Wings.colors(new Wings.Paint(look, 0, 100, 100));
            int in = 0, all = 0;
            for (int y = 0; y < Wings.H; y++) for (int x = 0; x < Wings.W / 2; x++) if (px[y * Wings.W + x] >>> 24 > 0) {
                all++;
                if (x >= Wings.LEFT && x < Wings.LEFT + Wings.WIDE && y >= Wings.TOP && y < Wings.TOP + Wings.HIGH) in++;
            }
            assertTrue(all > 20_000, look);
            assertEquals(all, in, look);
        }
    }
}
