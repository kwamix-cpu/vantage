package vantage.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PotionTimeTest {
    @Test void minutesAndSeconds() {
        assertEquals("05:46", PotionEffects.minutes(346 * 20));
        assertEquals("00:09", PotionEffects.minutes(9 * 20 + 19));
        assertEquals("1:05:00", PotionEffects.minutes(3900 * 20));
    }
}
