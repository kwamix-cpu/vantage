package vantage.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The box behind a number has the same room for every number it's likely to show. */
class SteadyTest {
    @Test void numbersGetTheSameRoom() {
        assertEquals(8888, Steady.eights(0, 4));
        assertEquals(Steady.eights(60, 4), Steady.eights(2537, 4));
        assertEquals(88888, Steady.eights(12000, 4));
        assertEquals(888, Steady.eights(-112, 2));
        assertEquals(888888888, Steady.eights(Integer.MIN_VALUE, 2));
    }

    @Test void textKeepsItsWordsAndDecimals() {
        assertEquals("88.88 b/s", Steady.room("5.61 b/s", 2));
        assertEquals(Steady.room("9:59 AM", 2), Steady.room("10:00 AM", 2));
        assertEquals("88h 88m", Steady.room("3h 7m", 2));
        assertEquals("-", Steady.room("-", 3));
    }
}
