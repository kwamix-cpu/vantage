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
}
