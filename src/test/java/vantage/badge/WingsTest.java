package vantage.badge;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wings: what a design becomes, how they flap, and their pictures. */
class WingsTest {
    private static Wings.Design design(String w) { return Wings.Design.of(JsonParser.parseString("{\"w\":" + w + "}").getAsJsonObject()); }

    @Test void nothingSetIsHowTheyWereMade() {
        assertEquals(new Wings.Design(new Wings.Paint("rose", 0, 100, 100, null), false), Wings.Design.PLAIN);
        assertEquals(Wings.Design.PLAIN, design("{}"));
    }

    @Test void settingsStayInTheirRange() {
        Wings.Design d = design("{\"look\":\"dragon\",\"hue\":360,\"sat\":999,\"lit\":1}");
        assertEquals("rose", d.paint().look());
        assertEquals(0, d.paint().hue());
        assertEquals(200, d.paint().sat());
        assertEquals(30, d.paint().lit());
    }

    @Test void onlyTheLookCanBeChanged() {
        assertEquals(Wings.Design.PLAIN, design("{\"speed\":0,\"flap\":200,\"fold\":0,\"size\":200,\"sweep\":0,\"up\":4,\"flat\":0}"), "wings made in an earlier beta sit like all others");
    }

    @Test void theyFlapUpAndDown() {
        float most = -99, least = 99;
        for (int t = 0; t < 40; t++) { float f = Wings.flapAt(t); most = Math.max(most, f); least = Math.min(least, f); }
        assertEquals(56, most, 0.5);
        assertEquals(-24, least, 0.5);
        assertEquals(Wings.flapAt(3), Wings.flapAt(43), 0.01, "2 seconds for a whole one");
        assertTrue(Wings.foldAt(0) > 55, "tips bent on the way up");
        assertTrue(Wings.foldAt(20) < -15, "and stretched out on the way down");
    }

    @Test void coloursTurnAndKeepGrey() {
        assertEquals(0x00FF00, Wings.recolor(0xFF0000, new Wings.Paint("rose", 120, 100, 100, null)));
        assertEquals(0x808080, Wings.recolor(0x808080, new Wings.Paint("rose", 200, 150, 100, null)));
        assertEquals(0x4C4C4C, Wings.recolor(0xFF0000, new Wings.Paint("rose", 0, 0, 100, null)));
    }

    @Test void everyPictureHasALeftWingWhereItsDrawnFrom() {
        for (String look : Wings.LOOKS) {
            int[] px = Wings.colors(new Wings.Paint(look, 0, 100, 100, null));
            int in = 0, all = 0;
            for (int y = 0; y < Wings.H; y++) for (int x = 0; x < Wings.W / 2; x++) if (px[y * Wings.W + x] >>> 24 > 0) {
                all++;
                if (x >= Wings.LEFT && x < Wings.LEFT + Wings.WIDE && y >= Wings.TOP && y < Wings.TOP + Wings.HIGH) in++;
            }
            assertTrue(all > 20_000, look);
            assertEquals(all, in, look);
        }
    }

    // ------------------------------------------------------------------ your own picture

    private static CapePictures.Pic pic(int[] px, int w, int h) throws Exception { return CapePictures.takeWings(Png.write(px, w, h)).pic(); }

    private static com.google.gson.JsonObject item(com.google.gson.JsonObject photo) {
        var w = new com.google.gson.JsonObject();
        w.add("photo", photo);
        var o = new com.google.gson.JsonObject();
        o.add("w", w);
        return o;
    }

    @Test void ourOwnFileComesBackAsItWas() throws Exception {
        Wings.Paint k = new Wings.Paint("crimson", 0, 100, 100, null);
        var o = WingsPhoto.place(CapePictures.takeWings(Wings.file(k)).pic());
        Wings.Design d = Wings.Design.of(item(o));
        assertTrue(d.paint().own().own());
        assertTrue(d.paint().own().ours());
        assertTrue(d.ourShape());
        int[] was = Wings.look("crimson"), is = Wings.colors(d.paint());
        long off = 0, all = 0;
        for (int i = 0; i < was.length; i++) if (was[i] >>> 24 == 255) for (int s = 0; s <= 24; s += 8) { all++; off += Math.abs((was[i] >> s & 255) - (is[i] >> s & 255)); }
        assertTrue(off / (double) all < 4, "off by " + off / (double) all);
    }

    @Test void onePairOnWhiteIsCutOutAndHalved() throws Exception {
        int w = 400, h = 200;
        int[] px = new int[w * h];
        for (int i = 0; i < px.length; i++) { int x = Math.abs(i % w - 200), y = i / w; px[i] = x > 10 && x < 180 && y > 40 && y < 160 - x / 2 ? 0xFF2040C0 : 0xFFFFFFFF; }
        var o = WingsPhoto.place(pic(px, w, h));
        WingsPhoto p = Wings.Design.of(item(o)).paint().own();
        assertTrue(p.own() && !p.ours() && p.cut() > 0);
        assertEquals(5000, p.r(), 300);
        assertTrue(!Wings.Design.of(item(o)).ourShape());
        int[] out = Wings.colors(Wings.Design.of(item(o)).paint());
        assertEquals(0xFF2040C0, out[(int) WingsLayer.ROOT_Y * Wings.W + 300]);
        assertEquals(out[250 * Wings.W + 300], out[250 * Wings.W + Wings.W - 1 - 300]);
    }

    @Test void anyOtherPictureFillsOurShape() throws Exception {
        int[] px = new int[300 * 200];
        for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | i % 300 * 255 / 300 << 16 | i / 300 << 8 | 90;
        var o = WingsPhoto.place(pic(px, 300, 200));
        Wings.Design d = Wings.Design.of(item(o));
        assertTrue(!d.paint().own().own() && d.ourShape());
        int[] out = Wings.colors(d.paint()), look = Wings.look("rose");
        for (int i = 0; i < look.length; i++) if (look[i] >>> 24 > 0 && i % Wings.W < 512) assertEquals(look[i] >>> 24, out[i] >>> 24);
    }

    @Test void gifsAreTurnedDown() {
        byte[] gif = java.util.Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7");
        assertEquals("Wings can't be a GIF. Use a PNG or JPG.", org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> CapePictures.takeWings(gif)).getMessage());
    }
}
