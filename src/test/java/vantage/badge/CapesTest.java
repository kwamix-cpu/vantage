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
        assertTrue(CapePictures.toSend(t.pic().id()).length() <= 1_620_000, "what the server takes");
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

    private static void round(JsonObject c, String what) {
        CapeArt.Look k = CapeArt.Look.of(c);
        assertTrue(k.moves(), what);
        int[] from = CapeArt.paint(k, 0, 4), to = CapeArt.paint(k, 0.99999f, 4);
        int far = 0;
        for (int i = 0; i < from.length; i++) if (Math.abs((from[i] & 255) - (to[i] & 255)) > 6 || Math.abs((from[i] >> 16 & 255) - (to[i] >> 16 & 255)) > 6) far++;
        assertTrue(far < from.length / 200, what + " ends where it began, but " + far + " dots don't");
        boolean moves = false;
        for (float t = 0.07f; t < 1; t += 0.13f) moves |= !Arrays.equals(from, CapeArt.paint(k, t, 4));
        assertTrue(moves, what + " moves");
    }

    @Test void everyEffectAndMoveGoesRound() {
        for (CapeEffects.Kind e : CapeEffects.KINDS) if (!e.name().equals("Lightning") && !e.name().equals("Glitch") && !e.name().equals("TV noise")) for (int speed : new int[]{1, 3}) round(json("{\"a\":\"#102030\",\"b\":\"#305080\",\"style\":\"Checks\",\"anim\":{\"fx\":[{\"k\":\"" + e.name() + "\",\"sp\":" + speed + "}]}}"), e.name());
        for (String m : CapeArt.PATTERN_MOVES) if (!m.equals("Still")) round(json("{\"a\":\"#102030\",\"b\":\"#305080\",\"c\":\"#FF0000\",\"style\":\"Diagonal\",\"pt\":7,\"anim\":{\"p\":\"" + m + "\",\"ps\":2}}"), m);   // turned a little, so no dots lie exactly on an edge
        for (String m : CapeArt.MARK_MOVES) if (!m.equals("Still") && !m.equals("Write") && !m.equals("Blink"))   // these two start over at once
            round(json("{\"style\":\"Plain\",\"layers\":[{\"k\":\"symbol\",\"v\":\"Crown\",\"col\":\"#FF3300\",\"mv\":\"" + m + "\",\"ms\":2,\"mo\":15}]}"), m);
    }

    @Test void keysMoveThings() {
        JsonObject c = json("{\"layers\":[{\"k\":\"symbol\",\"v\":\"Star\",\"ease\":\"Even\",\"keys\":[{\"t\":50,\"x\":80,\"y\":80,\"s\":40,\"r\":350},{\"t\":0,\"x\":20,\"y\":80,\"s\":20,\"r\":10}]}]}");
        CapeArt.Sticker s = CapeArt.stickers(c).get(0);
        assertEquals(2, s.at(0).x(), 0.01);
        assertEquals(5, s.at(0.25f).x(), 0.01);
        assertEquals(3, s.at(0.25f).size(), 0.01);
        assertEquals(0, s.at(0.25f).turn(), "the short way around");
        assertEquals(8, s.at(0.5f).x(), 0.01);
        assertEquals(5, s.at(0.75f).x(), 0.01, "and back to the first");
        round(c, "keys");
        c.getAsJsonArray("layers").get(0).getAsJsonObject().addProperty("hide", true);
        assertFalse(CapeArt.moves(c), "a hidden one doesn't count");
    }

    @Test void fineDrawingsAreKept() {
        JsonObject c = cape("style", "Plain");
        int[] big = new int[640];
        big[0] = 0xFFFF0000;
        CapeArt.art(c, big);
        CapeArt.fine(c, true);
        int[] px = CapeArt.art(c);
        assertEquals(2560, px.length);
        assertEquals(0xFFFF0000, px[41]);
        assertEquals(0, px[2]);
        for (int i = 0; i < px.length; i++) px[i] = i % 7 == 0 ? 0 : 0xFF000000 | i % 50 * 40000;
        CapeArt.art(c, px);
        assertArrayEquals(px, CapeArt.art(c));
        assertTrue(c.get("hd").getAsString().length() <= 5120);
        assertEquals(px[2 * 40 + 2], back(c)[(int) (2.5 * H / 64) * W + 5]);
        CapeArt.forOlder(c);
        assertEquals(640, c.get("art").getAsString().length(), "older versions get every other square");
        CapeArt.fine(c, false);
        assertFalse(c.has("hd"));
        assertEquals(640, CapeArt.art(c).length);
    }

    @Test void looksOfALayerChangeIt() {
        String at = "{\"a\":\"#808080\",\"b\":\"#808080\",\"style\":\"Plain\",\"layers\":[{\"k\":\"symbol\",\"v\":\"Circle\",\"col\":\"#C04040\",\"s\":60";
        int[] usual = back(json(at + "}]}"));
        for (String more : new String[]{"\"bl\":\"Multiply\"", "\"bl\":\"Screen\"", "\"bl\":\"Overlay\"", "\"bl\":\"Add\"", "\"gr\":true", "\"fx\":\"Shadow\"", "\"fx\":\"Glow\"", "\"wd\":50", "\"hide\":true"})
            assertFalse(Arrays.equals(usual, back(json(at + "," + more + "}]}"))), more);
        assertEquals(0xFF000000 | 0x80 * 0xC0 / 255 << 16 | 0x80 * 0x40 / 255 << 8 | 0x80 * 0x40 / 255, back(json(at + ",\"bl\":\"Multiply\"}]}"))[H / 2 * W + W / 2]);
        JsonObject c = json(at + "}]}");
        c.add("adj", json("{\"vivid\":0}"));
        int grey = CapeArt.paint(CapeArt.Look.of(c), 0, 4)[(1 + 8) * 4 * 256 + (1 + 5) * 4];
        assertEquals(grey & 255, grey >> 16 & 255);
    }

    @Test void olderSwitchesBecomeEffectsAndBack() {
        JsonObject c = cape("style", "Plain");
        c.add("anim", json("{\"shine\":true,\"edge\":true}"));
        CapeArt.Look was = CapeArt.Look.of(c);
        CapeArt.modern(c);
        assertEquals(was, CapeArt.Look.of(c));
        c.getAsJsonObject("anim").getAsJsonArray("fx").remove(0);
        CapeArt.forOlder(c);
        assertFalse(c.getAsJsonObject("anim").get("shine").getAsBoolean());
        assertTrue(c.getAsJsonObject("anim").get("edge").getAsBoolean());
    }

    /** A GIF with parts of w x h, each painted by draw (part, x, y). */
    private static byte[] gif(int w, int h, int parts, java.util.function.IntUnaryOperator draw) throws Exception {
        var to = new java.io.ByteArrayOutputStream();
        var gif = javax.imageio.ImageIO.getImageWritersByFormatName("gif").next();
        try (var out = javax.imageio.ImageIO.createImageOutputStream(to)) {
            gif.setOutput(out);
            gif.prepareWriteSequence(null);
            for (int i = 0; i < parts; i++) {
                var one = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) one.setRGB(x, y, draw.applyAsInt(i << 20 | y << 10 | x));
                gif.writeToSequence(new javax.imageio.IIOImage(one, null, null), null);
            }
            gif.endWriteSequence();
        } finally {
            gif.dispose();
        }
        return to.toByteArray();
    }

    @Test void gifsStaySharp() throws Exception {
        byte[] busy = gif(498, 280, 24, k -> { int i = k >> 20, x = k & 1023, y = k >> 10 & 1023; return (x + i * 5) * 3 % 256 << 16 | (y * 5 + x) % 256 << 8 | (x * y / 60 + i * 9) % 256; });
        CapePictures.Taken t = CapePictures.take(busy);
        assertEquals(24, t.frames());
        assertTrue(t.pic().h() / t.frames() >= 200, "a wide one still has enough dots to cover a cape: " + t.pic().h() / t.frames());
        assertTrue(CapePictures.toSend(t.pic().id()).length() <= 1_620_000, "what the server takes");
        CapeArt.Look k = CapeArt.Look.of(photo(t, ""));
        assertEquals(24, k.frames(), "each part once");
        assertEquals(CapeArt.S, k.dots(), "as sharp as a cape that stands still");
    }

    @Test void pixelArtGifsKeepTheirDots() throws Exception {
        byte[] art = gif(200, 320, 4, k -> { int i = k >> 20, x = (k & 1023) / 10, y = (k >> 10 & 1023) / 10; return (x + y + i) % 3 == 0 ? 0xFF0000 : (x * y + i) % 2 == 0 ? 0x00FF00 : 0x0000FF; });
        CapePictures.Pic p = CapePictures.take(art).pic();
        assertEquals(20, p.w());
        assertEquals(32 * 4, p.h());
    }

    /** A picture with something else at every place, so nothing about it can go wrong unseen. */
    private static CapePictures.Taken busy() throws Exception {
        int[] px = new int[300 * 480];
        for (int y = 0; y < 480; y++) for (int x = 0; x < 300; x++) px[y * 300 + x] = 0xFF000000 | (100 + x * 150 / 300) << 16 | (90 + y * 160 / 480) << 8 | ((x / 30 + y / 30) % 2 == 0 ? 220 : 110);
        return CapePictures.take(Png.write(px, 300, 480));
    }

    @Test void aPictureGoesOverTheEdges() throws Exception {
        for (boolean file : new boolean[]{false, true}) {
            int[] own = new int[64 * 32];
            for (int y = 0; y < 17; y++) for (int x = 0; x < 22; x++) own[y * 64 + x] = (x >= 1 && x < 11 || x >= 12) && y >= 1 ? 0xFFC0A000 + x * 8 : 0xFF000000;   // black sides, like many have
            JsonObject c = photo(file ? CapePictures.take(Png.write(own, 64, 32)) : busy(), "");
            c.addProperty("a", "#000000");
            c.addProperty("b", "#000000");
            int s = 8, w = 64 * s;
            int[] all = CapeArt.paint(CapeArt.Look.of(c), 0, s);
            for (int y = 0; y < 22 * s; y++) for (int x = 0; x < 22 * s; x++) assertTrue((all[y * w + x] >> 16 & 255) > 60, "no line of the colour under it at " + x + ", " + y);
            for (int x = 0; x < 10 * s; x++) {
                assertEquals(all[s * w + s + x], all[(s - 1) * w + s + x], "the top meets the back");
                assertEquals(all[(17 * s - 1) * w + s + x], all[(s - 1) * w + 11 * s + x], "the bottom meets the back");
            }
            for (int y = s; y < 17 * s; y++) {
                assertEquals(all[y * w + s], all[y * w + s - 1], "one side");
                assertEquals(all[y * w + 11 * s - 1], all[y * w + 11 * s], "the other side");
            }
            c.addProperty("ew", 10);
            c.addProperty("ec", "#00FF00");
            assertEquals(0xFF00FF00, CapeArt.paint(CapeArt.Look.of(c), 0, s)[5 * s * w + s / 2], "an edge you chose stays");
        }
    }

    @Test void picturesMoveAndGoRound() throws Exception {
        CapePictures.Taken t = busy();
        for (String m : CapeArt.PHOTO_MOVES) if (!m.equals("Still") && !m.equals("Glitch")) round(photo(t, ",\"mv\":\"" + m + "\",\"ms\":2"), m);
        for (String m : CapeArt.PHOTO_MOVES) if (!m.equals("Turn over") && !m.equals("Fade")) {
            JsonObject c = photo(t, ",\"mv\":\"" + m + "\"");
            c.addProperty("a", "#00FF00");
            for (float at = 0; at < 1; at += 0.13f) for (int d : CapeArt.back(CapeArt.Look.of(c), at, 20, 32)) assertTrue(d != 0xFF00FF00, m + " shows no bar of the colour under it");
        }
        CapeArt.Look g = CapeArt.Look.of(photo(t, ",\"mv\":\"Glitch\""));
        assertTrue(java.util.stream.IntStream.range(0, 12).mapToObj(i -> Arrays.hashCode(CapeArt.paint(g, (i + 0.5f) / 12, 4))).distinct().count() > 3, "it jumps about");
    }

    @Test void pictureSettingsChangeIt() throws Exception {
        CapePictures.Taken t = busy();
        int[] usual = back(photo(t, ""));
        for (String more : new String[]{"shp\":0", "shp\":200", "con\":40", "hue\":120", "fade\":50", "wide\":200"}) assertFalse(Arrays.equals(usual, back(photo(t, ",\"" + more))), more);
        int[] flat = new int[100 * 100];
        Arrays.fill(flat, 0xFF336699);
        for (float sharp : new float[]{0, 0.5f, 1.5f, 2}) assertArrayEquals(flat, CapePictures.sharpen(flat, 100, 100, sharp), "one colour stays that colour");
    }

    @Test void effectSettingsChangeThem() {
        String at = "{\"a\":\"#102030\",\"b\":\"#305080\",\"anim\":{\"fx\":[{\"k\":\"Snow\",\"n\":300";
        CapeArt.Look usual = CapeArt.Look.of(json(at + "}]}}"));
        for (String more : new String[]{"\"see\":30", "\"at\":\"Top\"", "\"at\":\"Bottom\"", "\"at\":\"Middle\"", "\"at\":\"Edges\"", "\"o\":40", "\"w\":60"}) {
            JsonObject c = json(at + "," + more + "}]}}");
            assertFalse(Arrays.equals(CapeArt.paint(usual, 0.3f, 4), CapeArt.paint(CapeArt.Look.of(c), 0.3f, 4)), more);
            round(c, more);
        }
        assertEquals(usual, CapeArt.Look.of(json(at + ",\"see\":100,\"o\":0,\"w\":0}]}}")));
    }

    @Test void bigPicturesKeepTheirDetail() throws Exception {
        int[] px = new int[1920 * 1080];
        for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | i % 1920 / 8 << 16 | i / 1920 / 5 << 8 | 90;
        CapePictures.Pic p = CapePictures.take(Png.write(px, 1920, 1080)).pic();
        assertTrue(p.h() >= 16 * CapeArt.S_PICTURE, "enough dots to cover a cape: " + p.h());
    }

    @Test void fewerColoursStayClose() {
        int[] px = new int[256 * 256];
        for (int i = 0; i < px.length; i++) px[i] = i < 256 ? 0 : 0xFF000000 | i % 256 << 16 | i / 256 << 8 | 90;
        for (int mix : new int[]{0, 20}) {
            int[] now = Colors.fewer(px, 256, mix);
            assertTrue(Arrays.stream(now).distinct().count() <= 256);
            assertEquals(0, now[0], "see-through stays");
            for (int i = 256; i < px.length; i++) for (int sh = 0; sh <= 16; sh += 8) assertTrue(Math.abs((now[i] >> sh & 255) - (px[i] >> sh & 255)) < 45);
        }
    }

    @Test void gifPartsAreCounted() {
        assertEquals(0, CapePictures.gifFrames(new byte[]{1, 2, 3}));
        byte[] g = {'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, 0, 0, 0,
                0x21, (byte) 0xF9, 4, 0, 10, 0, 0, 0, 0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 68, 1, 0,
                0x21, (byte) 0xF9, 4, 0, 10, 0, 0, 0, 0x2C, 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 68, 1, 0, 0x3B};
        assertEquals(2, CapePictures.gifFrames(g));
        assertEquals(1, CapePictures.gifFrames(Arrays.copyOf(g, 38)));
    }

    /** Every symbol has its own letter in Vantage's font, in the same order. */
    @Test void rolesHaveAnIconForEverySymbol() throws Exception {
        String json = new String(getClass().getResourceAsStream("/assets/vantage/font/badge.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        StringBuilder all = new StringBuilder();
        for (var e : com.google.gson.JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("providers").get(1).getAsJsonObject().getAsJsonArray("chars")) all.append(e.getAsString());
        int n = CapeMarks.symbols().size();
        for (int i = 0; i < all.length(); i++) assertEquals(i < n ? RoleLook.FIRST_ICON + i : 0, all.charAt(i), "icon " + i);
        assertTrue(all.length() >= n);
        var sheet = javax.imageio.ImageIO.read(getClass().getResourceAsStream("/assets/vantage/textures/font/role_icons.png"));
        for (int i = 0; i < n; i++) {
            CapeMarks.Mask m = CapeMarks.symbol(CapeMarks.symbols().get(i));
            assertEquals(m.at(32.5f / 64, 32.5f / 64), (sheet.getRGB(i % 8 * 64 + 32, i / 8 * 64 + 32) >>> 24) / 255f, 0.02f, CapeMarks.symbols().get(i));
        }
    }

    @Test void roleLooks() {
        RoleLook old = RoleLook.of("VIP", 0xFFAA00, null);
        assertFalse(old.moves());
        assertEquals("VIP", old.draw(0).getString());
        assertEquals(0xFFAA00, old.draw(0).getSiblings().get(0).getStyle().getColor().getValue());
        assertTrue(old.draw(0).getSiblings().get(0).getStyle().isBold());
        JsonObject o = com.google.gson.JsonParser.parseString("{ic:'Crown',c2:'#0000FF',fade:true,br:'[]',nc:'#00FF00',thin:true}").getAsJsonObject();
        RoleLook k = RoleLook.of("King", 0xFF0000, o);
        assertEquals((char) (RoleLook.FIRST_ICON + CapeMarks.symbols().indexOf("Crown")) + " [King]", k.draw(0).getString());
        assertEquals(0xFF0000, k.at(0, 0));
        assertEquals(0x0000FF, k.at(1, 0));
        assertEquals(0x00FF00, k.nameColor());
        for (String m : RoleLook.MOVES) for (int sp = 1; sp <= 5; sp++) {
            o.addProperty("an", m);
            o.addProperty("sp", sp);
            RoleLook x = RoleLook.of("King", 0xFF0000, o);
            assertEquals(!m.equals("Still"), x.moves());
            java.util.Set<Integer> seen = new java.util.HashSet<>();
            for (int st = 0; st < 60; st++) seen.add(x.at(0.5f, st));
            assertEquals(x.moves(), seen.size() > 1, m);
        }
        o.addProperty("ic", "Nothing like it");
        o.addProperty("br", "oops");
        assertEquals("King", RoleLook.of("King", 0, o).draw(0).getString());
    }
}
