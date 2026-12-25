package vantage.badge;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CapesTest {
    private static final int A = 0xFF102030, B = 0xFFC0D0E0;

    private static JsonObject cape(String... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("a", "#102030");
        o.addProperty("b", "#C0D0E0");
        for (int i = 0; i < kv.length; i += 2) o.addProperty(kv[i], kv[i + 1]);
        return o;
    }

    @Test void everyPatternButPlainShowsTwoColours() {
        for (String s : Capes.STYLES) {
            Set<Integer> seen = new HashSet<>();
            for (int c : Capes.back(cape("style", s))) { seen.add(c); assertEquals(0xFF, c >>> 24, s); }
            assertEquals(s.equals("Plain"), seen.size() == 1, s);
            assertEquals(!Capes.THREE.contains(s), Arrays.equals(Capes.back(cape("style", s)), Capes.back(cape("style", s, "c", "#FF0000"))), s + " and the third colour");
        }
    }

    @Test void oldCapesLookTheSame() {
        for (int y = 0; y < 16; y++) for (int x = 0; x < 10; x++) {
            assertEquals(y / 3 % 2 == 0 ? A : B, Capes.at(x + 0.5f, y + 0.5f, A, B, 0, 1, "Stripes"));
            assertEquals((x / 2 + y / 2) % 2 == 0 ? A : B, Capes.at(x + 0.5f, y + 0.5f, A, B, 0, 1, "Checks"));
        }
    }

    @Test void symbolsAndEdgesAreDrawn() {
        int[] plain = Capes.back(cape("style", "Plain"));
        for (String m : Capes.symbols()) assertEquals(m.equals("None"), Arrays.equals(plain, Capes.back(cape("style", "Plain", "mark", m, "mc", "#FF0000"))), m);
        int[] e = Capes.back(cape("style", "Plain", "edge", "Thick", "ec", "#00FF00"));
        assertEquals(0xFF00FF00, e[0]);
        assertEquals(A, e[10 * Capes.S * 8 * Capes.S + 5 * Capes.S]);
    }
}
