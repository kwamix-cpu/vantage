package vantage.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogoTest {
    @Test void theLogoCanAlwaysSitExactlyOnThePoint() {
        assertEquals(10, Logo.cell(9.2f, 960));
        assertEquals(9, Logo.cell(9.2f, 961));
        for (float want = 0.5f; want < 30; want += 0.7f)
            for (int x2 = 900; x2 < 902; x2++) assertEquals(0, x2 - Logo.WIDTH * Logo.cell(want, x2) & 1);
    }
}
