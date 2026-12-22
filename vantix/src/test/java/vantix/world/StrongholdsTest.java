package vantix.world;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrongholdsTest {
    /** Puts strongholds of the first ring the way the game does, moved as far to a biome as it can move them. */
    @Test void noneIsCloserThanTheLimit() {
        Random r = new Random(7);
        for (int distance : new int[] {1, 8, 32, 100}) {
            double limit = Strongholds.nearest(distance);
            for (int i = 0; i < 200_000; i++) {
                double angle = r.nextDouble() * Math.PI * 2, far = 4 * distance + (r.nextDouble() - 0.5) * (distance * 2.5);
                long x = Math.round(Math.cos(angle) * far) + r.nextInt(15) - 7, z = Math.round(Math.sin(angle) * far) + r.nextInt(15) - 7;
                assertTrue(Math.sqrt(x * x + z * z) >= limit);
            }
        }
    }

    @Test void looksBeforeAnyoneGetsThere() {
        double nearest = Strongholds.nearest(32);
        assertEquals(76.4, nearest, 0.1);
        assertFalse(Strongholds.near(0, nearest));
        assertTrue(Strongholds.near(nearest - 40, nearest));
    }
}
