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

    @Test void bothSidesAreTheSameShapeWithSoftEdges() {
        for (int w : new int[]{22, 45, 101}) {
            int h = w * 10 / 11, soft = 0;
            int[] p = Logo.pixels(w, h);
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int a = p[y * w + x] >>> 24;
                    assertEquals(a, p[y * w + w - 1 - x] >>> 24, 5, x + "," + y);
                    if (a > 0 && a < 255) soft++;
                }
            assertTrue(soft > h, "smooth edges");
            assertEquals(0, p[h / 2 * w + w / 2], "clear in the middle, where the crosshair is");
        }
    }
}
