package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FaceTest {
    @Test void everySizeHasItsLetters() {
        for (float p = 0.5f; p < 10; p += 0.05f)
            assertNotNull(FaceTest.class.getResource("/assets/vantage/font/ui_" + Face.index(p) + ".json"), "no letters for " + p);
        assertEquals(6, Face.index(1.5f), "small text at two pixels per unit");
        assertEquals(9, Face.index(2.25f), "and at three");
    }
}
