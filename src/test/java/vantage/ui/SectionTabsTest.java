package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SectionTabsTest {
    @Test void tabsThatDontFitGoOnTheNextLine() {
        assertArrayEquals(new int[]{0, 0, 1, 1}, MenuScreen.lines(new int[]{40, 40, 40, 40}, 4, 100));
        assertArrayEquals(new int[]{0, 0, 0}, MenuScreen.lines(new int[]{40, 40, 12}, 4, 100), "exactly full");
        assertArrayEquals(new int[]{0, 1}, MenuScreen.lines(new int[]{200, 40}, 4, 100), "one too long is alone, not after an empty line");
        assertArrayEquals(new int[0], MenuScreen.lines(new int[0], 4, 100));
    }
}
