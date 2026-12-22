package vantage.perf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SightTest {
    /** A cow-sized box standing at z = 20, looked at from the origin. */
    private static boolean cow(Sight.Blocks b, double x) { return Sight.seen(b, 0.5, 1.6, 0.5, x - 0.7, 0, 19.3, x + 0.7, 1.6, 20.7); }

    @Test void seenInTheOpen() { assertTrue(cow((x, y, z) -> false, 0.5)); }

    @Test void floorDoesNotHideWhatStandsOnIt() { assertTrue(cow((x, y, z) -> y < 0, 0.5)); }

    @Test void hiddenByAWall() { assertFalse(cow((x, y, z) -> z == 10, 0.5)); }

    @Test void seenOverALowWall() { assertTrue(cow((x, y, z) -> z == 18 && y < 1, 0.5)); }

    /** Any one-block hole that lines up with the box lets it be seen, wherever the hole is. */
    @Test void seenThroughAnyHoleThatShowsIt() {
        for (int hx = -1; hx <= 1; hx++) {
            int holeX = hx;
            // the box in the middle of what this hole shows
            double x = 0.5 + (holeX + 0.5 - 0.5) * 2;
            assertTrue(cow((bx, y, z) -> z == 10 && !(bx == holeX && y == 1), x), "hole at " + holeX);
        }
    }

    @Test void seenPastTheEdgeOfAWall() { assertTrue(cow((x, y, z) -> z == 10 && x < 0, 0.5)); }

    @Test void hugeBoxesAlwaysShow() { assertTrue(Sight.seen((x, y, z) -> z == 10, 0, 1, 0, -8, 0, 20, 8, 8, 36)); }

    @Test void neverHiddenFromInside() { assertTrue(Sight.seen((x, y, z) -> true, 0.5, 0.5, 0.5, 0, 0, 0, 1, 1, 1)); }

    @Test void looksDownwardsAndBackwardsToo() {
        assertFalse(Sight.seen((x, y, z) -> y == -5, 0.5, 1.6, 0.5, -10, -12, -10, -9, -11, -9));
        assertTrue(Sight.seen((x, y, z) -> y == 5, 0.5, 1.6, 0.5, -10, -12, -10, -9, -11, -9));
    }
}
