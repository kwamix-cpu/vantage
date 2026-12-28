package vantage.hud;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HudNumbersTest {
    @Test void aTeleportIsNoSpeed() {
        assertEquals(20, SpeedHud.moved(1, 0, 0, 1), 1e-9);
        assertEquals(10, SpeedHud.moved(1, 0, 0, 2), 1e-9);
        assertEquals(-1, SpeedHud.moved(500, 0, 0, 1));
        assertEquals(-1, SpeedHud.moved(1, 0, 0, 0));
        assertEquals(-1, SpeedHud.moved(1, 0, 0, 40), "too long since the last look");
    }

    @Test void pingBarsFollowTheColours() {
        assertEquals(4, PingHud.lit(20, 80, 150));
        assertEquals(3, PingHud.lit(80, 80, 150));
        assertEquals(2, PingHud.lit(150, 80, 150));
        assertEquals(1, PingHud.lit(300, 80, 150));
    }

    @Test void anEffectTakenAgainStartsFull() {
        Map<String, int[]> full = new HashMap<>();
        assertEquals(600, PotionEffects.full(full, "speed", 0, 600));
        assertEquals(600, PotionEffects.full(full, "speed", 0, 100));
        assertEquals(400, PotionEffects.full(full, "speed", 0, 400), "drunk again");
        assertEquals(300, PotionEffects.full(full, "speed", 1, 300), "a stronger one");
    }

    @Test void onlyPlacesAreHiddenWhileStreaming() {
        assertTrue(CustomText.where("x") && CustomText.where("y") && CustomText.where("z"));
        assertFalse(CustomText.where("ping"));
    }
}
