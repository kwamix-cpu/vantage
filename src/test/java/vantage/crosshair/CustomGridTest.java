package vantage.crosshair;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CustomGridTest {
    @Test void anOldDrawingLooksTheSame() {
        boolean[] old = new boolean[21 * 21];
        StringBuilder saved = new StringBuilder();
        for (int i = 0; i < old.length; i++) saved.append((old[i] = i % 5 == 0 || i == 1) ? '1' : '0');
        boolean[] now = CustomGrid.parse(saved.toString());
        for (int px = 1; px <= 4; px++) {
            var a = CrosshairShapes.buildCustom(old, 21, px, 0, 1, 480, 270);
            var b = CrosshairShapes.buildCustom(now, CustomGrid.N, px, 0, 1, 480, 270);
            assertArrayEquals(a.fill().toArray(), b.fill().toArray());
            assertArrayEquals(a.outline().toArray(), b.outline().toArray());
        }
    }

    @Test void aNewDrawingIsReadAsSaved() {
        StringBuilder s = new StringBuilder("0".repeat(CustomGrid.N * CustomGrid.N));
        s.setCharAt(0, '1');
        s.setCharAt(s.length() - 1, '1');
        boolean[] c = CustomGrid.parse(s.toString());
        assertTrue(c[0] && c[c.length - 1]);
        assertFalse(c[1]);
    }
}
