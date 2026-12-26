package vantage.badge;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CapesTest {
    private static final int A = 0xFF102030, B = 0xFFC0D0E0, W = 80, H = 128;

    private static JsonObject cape(String... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("a", "#102030");
        o.addProperty("b", "#C0D0E0");
        for (int i = 0; i < kv.length; i += 2) o.addProperty(kv[i], kv[i + 1]);
        return o;
    }

    private static JsonObject json(String s) { return JsonParser.parseString(s).getAsJsonObject(); }

    private static int[] back(JsonObject c) { return CapeArt.face(CapeArt.Look.of(c), W, H); }

    @Test void everyPatternButPlainShowsTwoColours() {
        for (String s : CapeArt.STYLES) {
            Set<Integer> seen = new HashSet<>();
            for (int c : back(cape("style", s))) { seen.add(c); assertEquals(0xFF, c >>> 24, s); }
            assertEquals(s.equals("Plain"), seen.size() == 1, s);
            assertEquals(!CapeArt.THREE.contains(s), Arrays.equals(back(cape("style", s)), back(cape("style", s, "c", "#FF0000"))), s + " and the third colour");
            JsonObject big = cape("style", s);
            big.addProperty("ps", 200);
            assertEquals(!CapeArt.SIZED.contains(s), Arrays.equals(back(cape("style", s)), back(big)), s + " and its size");
        }
    }

    @Test void oldPatternsLookTheSame() {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 10; x++) {
            assertEquals(y / 3 % 2 == 0 ? A : B, CapeArt.pattern(x + 0.5f, y + 0.5f, 0, 0, A, B, 0, 1, "Stripes"));
            assertEquals((x / 2 + y / 2) % 2 == 0 ? A : B, CapeArt.pattern(x + 0.5f, y + 0.5f, 0, 0, A, B, 0, 1, "Checks"));
        }
    }

    @Test void symbolsWordsAndEdgesAreDrawn() {
        int[] plain = back(cape("style", "Plain"));
        for (String m : CapeArt.symbols()) assertFalse(Arrays.equals(plain, back(cape("style", "Plain", "mark", m, "mc", "#FF0000"))), m);
        assertArrayEquals(plain, back(cape("style", "Plain", "mark", "None")));
        int[] e = back(cape("style", "Plain", "edge", "Thick", "ec", "#00FF00"));
        assertEquals(0xFF00FF00, e[0]);
        assertEquals(A, e[W * H / 2 + W / 2]);
        for (char ch = 'A'; ch <= 'Z'; ch++) assertNotNull(CapeMarks.text(String.valueOf(ch), false), String.valueOf(ch));
        CapeArt.Sticker s = CapeArt.stickers(json("{\"layers\":[{\"k\":\"text\",\"v\":\"A very long name\",\"s\":120}]}")).get(0);
        assertTrue(s.width() <= 9.7f, "words fit on the cape");
    }

    @Test void olderCapesKeepTheirLook() {
        for (JsonObject o : new JsonObject[]{cape("style", "Waves", "size", "Big", "mark", "Crown", "mc", "#FFAA00", "spot", "Top", "msize", "Big", "edge", "Thin"),
                json("{\"a\":\"#112233\",\"b\":\"#445566\",\"style\":\"Fade\",\"flip\":true,\"shade\":true}")}) {
            JsonObject m = o.deepCopy();
            CapeArt.modern(m);
            assertEquals(CapeArt.Look.of(o), CapeArt.Look.of(m));
            JsonObject both = m.deepCopy();
            CapeArt.forOlder(both);
            assertEquals(CapeArt.Look.of(m), CapeArt.Look.of(both));
            both.remove("layers");
            for (String k : new String[]{"ps", "pt", "ew", "folds", "dark", "wings"}) both.remove(k);
            assertEquals(CapeArt.Look.of(o), CapeArt.Look.of(both), "what older versions see");
        }
    }

    @Test void drawingsAreKept() {
        int[] px = new int[CapeArt.ART_W * CapeArt.ART_H];
        px[0] = 0xFFFF0000;
        px[639] = 0xFF00FF00;
        JsonObject c = cape();
        CapeArt.art(c, px);
        assertArrayEquals(px, CapeArt.art(c));
        assertEquals(0xFFFF0000, back(c)[0]);
        for (int i = 0; i < 640; i++) px[i] = 0xFF000000 | i * 9973;
        CapeArt.art(c, px);
        assertTrue(c.get("pal").getAsString().length() <= 200 && c.get("art").getAsString().length() == 640);
        CapeArt.art(c, new int[640]);
        assertFalse(c.has("art") || c.has("pal"));
    }

    @Test void nonsenseFromTheServerStillPaints() {
        CapeArt.paint(CapeArt.Look.of(json("{\"a\":5,\"layers\":[3,{},{\"k\":\"text\",\"v\":\"\\u00e9\"},{\"v\":\"Star\",\"s\":-4,\"x\":\"q\"}],\"art\":\"az~\",\"pal\":\"zz,\",\"ps\":0,\"ew\":999}")));
    }

    private static JsonObject photo(CapePictures.Taken t, String more) {
        JsonObject c = cape("style", "Plain");
        c.add("photo", json("{\"id\":\"" + t.pic().id() + "\",\"n\":" + t.frames() + ",\"file\":" + t.file() + more + "}"));
        return c;
    }

    /** w x h dots of one colour with a square of another in the middle. */
    private static int[] square(int w, int h, int around, int in) {
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = Math.abs(x - w / 2) < w / 4 && Math.abs(y - h / 2) < h / 4 ? in : around;
        return px;
    }

    @Test void aPictureGoesOnTheCape() throws Exception {
        CapePictures.Taken t = CapePictures.take(Png.write(square(100, 160, 0xFFFFFFFF, 0xFFFF0000), 100, 160));
        assertEquals(1, t.frames());
        assertFalse(t.file());
        int[] on = back(photo(t, ""));
        assertEquals(0xFFFFFFFF, on[0]);
        assertEquals(0xFFFF0000, on[H / 2 * W + W / 2]);
        int[] cut = back(photo(t, ",\"cut\":20"));
        assertEquals(A, cut[0], "the background is taken out");
        assertEquals(0xFFFF0000, cut[H / 2 * W + W / 2]);
        int[] small = back(photo(t, ",\"s\":30"));
        assertEquals(A, small[0]);
        assertEquals(0xFFFF0000, small[H / 2 * W + W / 2]);
        assertArrayEquals(on, back(photo(t, ",\"mv\":\"Dance\",\"tone\":\"Loud\"")), "words it doesn't know are left out");
        back(photo(t, ",\"s\":\"x\",\"x\":[],\"r\":{}"));
    }

    @Test void aBigPictureIsMadeSmallAndStaysTheSamePicture() throws Exception {
        java.util.Random r = new java.util.Random(1);
        int[] px = new int[900 * 1400];
        for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | r.nextInt(0x1000000);
        CapePictures.Taken t = CapePictures.take(Png.write(px, 900, 1400));
        assertTrue(CapePictures.toSend(t.pic().id()).length() < 700_000, "the server takes 700 000");
        assertEquals(900 / 1400f, t.pic().w() / (float) t.pic().h(), 0.02);
        assertThrows(IllegalArgumentException.class, () -> CapePictures.take("not a picture".getBytes()));
    }

    @Test void aCapeFileKeepsItsPlaces() throws Exception {
        int[] px = new int[64 * 32];
        for (int y = 0; y < 17; y++) for (int x = 0; x < 22; x++) px[y * 64 + x] = x >= 1 && x < 11 && y >= 1 ? 0xFF00FF00 : 0xFF0000FF;
        for (int y = 2; y < 22; y++) for (int x = 24; x < 46; x++) px[y * 64 + x] = 0xFFFF00FF;
        CapePictures.Taken t = CapePictures.take(Png.write(px, 64, 32));
        assertTrue(t.file());
        JsonObject c = photo(t, "");
        c.addProperty("wings", "Same");
        int s = CapeArt.S, w = 64 * s;
        int[] all = CapeArt.paint(CapeArt.Look.of(c));
        assertEquals(0xFF00FF00, all[5 * s * w + 5 * s]);
        assertEquals(0xFF0000FF, all[5 * s * w + 15 * s], "its own inside");
        assertEquals(0xFFFF00FF, all[10 * s * w + 40 * s], "its own elytra");
        assertEquals(0, all[25 * s * w + 50 * s] >>> 24);
    }

    /** A cape file as people have them: saved bigger, with a background, or with see-through parts on the back. */
    private static int[] capeFile(int w, int h, int behind, boolean holes) {
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int cx = x * 64 / w, cy = y * 32 / h;
            px[y * w + x] = cx < 22 && cy < 17 && !(cy == 0 && (cx == 0 || cx == 21)) && !(holes && cy > 4) ? 0xFFD02020 : behind;
        }
        return px;
    }

    @Test void capeFilesAreKnownInAnySize() throws Exception {
        for (int[] size : new int[][]{{64, 32}, {128, 64}, {2048, 1024}, {1000, 500}, {600, 300}, {355, 178}})
            for (int behind : new int[]{0, 0xFFFFFFFF, 0xFF000000})
                for (boolean holes : new boolean[]{false, true}) {
                    String what = size[0] + "x" + size[1] + " on " + Integer.toHexString(behind) + (holes ? " with holes" : "");
                    CapePictures.Taken t = CapePictures.take(Png.write(capeFile(size[0], size[1], behind, holes), size[0], size[1]));
                    assertTrue(t.file(), what);
                    JsonObject c = photo(t, "");
                    c.addProperty("wings", "Same");
                    int s = CapeArt.S, w = 64 * s;
                    int[] all = CapeArt.paint(CapeArt.Look.of(c));
                    assertEquals(0xFFD02020, all[3 * s * w + 5 * s], what);
                    if (!holes) assertEquals(0xFFD02020, all[14 * s * w + 5 * s], what);
                    if (!holes) assertEquals(0xFFD02020, all[8 * s * w + 40 * s], "the wings match when the file has none, " + what);
                }
    }

    @Test void widePicturesAreNotCapeFiles() throws Exception {
        int[] px = new int[400 * 200];
        for (int y = 0; y < 200; y++) for (int x = 0; x < 400; x++) px[y * 400 + x] = 0xFF000000 | x * 255 / 400 << 16 | y;
        assertFalse(CapePictures.take(Png.write(px, 400, 200)).file(), "a photo");
        for (int y = 0; y < 200; y++) for (int x = 0; x < 400; x++) px[y * 400 + x] = Math.hypot(x - 200, y - 100) < 80 ? 0xFFFF0000 : 0;
        assertFalse(CapePictures.take(Png.write(px, 400, 200)).file(), "a logo in the middle");
    }

    @Test void movingCapesGoRound() throws Exception {
        for (String s : CapeArt.STYLES) {
            JsonObject c = cape("style", s, "c", "#FF0000");
            c.add("anim", json("{\"p\":\"Flow\"}"));
            CapeArt.Look k = CapeArt.Look.of(c);
            assertEquals(CapeArt.FLOWS.contains(s), k.moves(), s);
            assertArrayEquals(CapeArt.paint(CapeArt.Look.of(cape("style", s, "c", "#FF0000")), 0, 4), CapeArt.paint(k, 0, 4), s + " begins as it looks standing still");
            if (k.moves()) assertFalse(Arrays.equals(CapeArt.paint(k, 0, 4), CapeArt.paint(k, 0.37f, 4)), s + " moves");
        }
        assertEquals(1, CapeArt.Look.of(cape()).frames());
        JsonObject c = cape();
        c.add("anim", json("{\"shine\":true,\"spark\":true,\"edge\":true,\"sec\":10}"));
        CapePictures.Taken again = CapePictures.take(CapeArt.file(c));   // a moving cape saved as a file comes back moving
        assertTrue(again.file());
        assertEquals(CapeArt.Look.of(c).frames(), again.frames());
    }

    @Test void gifPartsAreCounted() {
        assertEquals(0, CapePictures.gifFrames(new byte[]{1, 2, 3}));
        byte[] g = {'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, 0, 0, 0,
                0x21, (byte) 0xF9, 4, 0, 10, 0, 0, 0, 0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 68, 1, 0,
                0x21, (byte) 0xF9, 4, 0, 10, 0, 0, 0, 0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 68, 1, 0, 0x3B};
        assertEquals(2, CapePictures.gifFrames(g));
        assertEquals(1, CapePictures.gifFrames(Arrays.copyOf(g, 38)));
    }
}
