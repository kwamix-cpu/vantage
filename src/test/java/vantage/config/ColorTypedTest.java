package vantage.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ColorTypedTest {
    @Test void onlyRealColoursAreTaken() {
        ColorOption c = new ColorOption("test.typed", "", "", 0xFFFFFFFF, true), plain = new ColorOption("test.typedPlain", "", "", 0xFFFFFFFF, false);
        assertTrue(c.takes("#12aBcD") && c.takes("12ABCD") && c.takes("accent"));
        assertFalse(c.takes("") || c.takes("red") || c.takes("#12") || c.takes("-12345"));
        assertFalse(plain.takes("accent"));
    }
}
