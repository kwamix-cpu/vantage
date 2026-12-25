package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ColorNamesTest {
    @Test void namesColoursLikePeopleDo() {
        assertEquals("Red", ColorNames.of(0xF01010));
        assertEquals("Black", ColorNames.of(0x050505));
        assertEquals("White", ColorNames.of(0xFFFFFE));
        assertEquals("Cyan", ColorNames.of(0xFF22C3E6 & 0xFFFFFF));
        assertEquals("Cyan", ColorNames.of(0xFF22C3E6));   // with alpha in front
        for (int c : ColorNames.QUICK) assertFalse(ColorNames.of(c).isEmpty());
    }
}
