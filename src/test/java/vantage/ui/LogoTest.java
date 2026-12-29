package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogoTest {
    @Test void theLogoCanAlwaysSitExactlyOnThePoint() {
        assertEquals(92, Logo.matching(92, 960));
        assertEquals(93, Logo.matching(92.2f, 961));
        for (float want = 0.5f; want < 200; want += 0.7f)
            for (int x2 = 900; x2 < 902; x2++) assertEquals(0, x2 - Logo.matching(want, x2) & 1);
    }

    @Test void theRightArmIsTheNorthernLightsAndEdgesAreSoft() {
        for (int w : new int[]{25, 48, 96}) {
            int h = w * 104 / 100, soft = 0, white = 0, green = 0;
            int[] p = Logo.pixels(w, h);
            for (int c : p) {
                int a = c >>> 24;
                if (a > 0 && a < 255) soft++;
                if (a < 200) continue;
                if ((c & 0xFFFFFF) == 0xFFFFFF) white++;
                else if ((c >> 8 & 255) > (c >> 16 & 255)) green++;
            }
            assertTrue(soft > h, "smooth edges");
            assertTrue(white > w && green > w, white + " white, " + green + " green");
            assertEquals(0, p[h / 2 * w + (int) (w * Logo.MIDDLE)] >>> 24, "clear in the fold, where the crosshair is");
        }
    }
}
