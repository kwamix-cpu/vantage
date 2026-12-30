package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FaceTest {
    @Test void everyTextFontHasEverySize() {
        assertEquals(Face.NAMES.length, Face.FILES.length);
        for (int f = 1; f < Face.FILES.length; f++) for (float p = 0.5f; p < 10; p += 0.05f) {
            String file = Face.FILES[f] + "_" + Face.size(f, Face.index(p));
            assertNotNull(FaceTest.class.getResource("/assets/vantage/font/" + file + ".json"), "no letters: " + file);
        }
    }

    @Test void everyLetterItClaimsIsInEveryFile() throws Exception {
        for (int f = 2; f < Face.FILES.length; f++) try (var in = FaceTest.class.getResourceAsStream("/assets/vantage/font/" + Face.FILES[f] + ".ttf")) {
            var font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in);
            for (char c = 0; c < 0xFFFF; c++) if (Face.has(c)) assertTrue(font.canDisplay(c), Face.NAMES[f] + " lacks " + Integer.toHexString(c));
        }
    }

    @Test void everySizeHasItsLetters() {
        for (float p = 0.5f; p < 10; p += 0.05f)
            assertNotNull(FaceTest.class.getResource("/assets/vantage/font/ui_" + Face.index(p) + ".json"), "no letters for " + p);
        assertEquals(6, Face.index(1.5f), "small text at two pixels per unit");
        assertEquals(9, Face.index(2.25f), "and at three");
    }
}
