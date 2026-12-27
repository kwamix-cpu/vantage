package vantage.combat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RangeTimeTest {
    private static final long MS = 1_000_000L;

    @BeforeEach void start() { RangeTime.clear(); }

    @Test void theTimeStartsWhenYouSeeThemComeIntoRange() {
        RangeTime.see(1, 0.3, true, 0);
        RangeTime.see(1, -0.1, true, 50 * MS);   // three quarters of the way there, drawn over the next 50 ms
        assertEquals(112, RangeTime.hit(1, 200 * MS), 1);
    }

    @Test void onlyTheFirstHitIsTimedUntilTheyLeave() {
        RangeTime.see(1, 1, true, 0);
        RangeTime.see(1, -1, true, 50 * MS);
        assertEquals(25, RangeTime.hit(1, 100 * MS));
        RangeTime.see(1, -1, true, 100 * MS);
        assertEquals(RangeTime.NONE, RangeTime.hit(1, 600 * MS));
        RangeTime.see(1, 1, true, 650 * MS);
        assertEquals(RangeTime.NONE, RangeTime.hit(1, 660 * MS), "out of range");
        RangeTime.see(1, -1, true, 700 * MS);
        assertEquals(75, RangeTime.hit(1, 800 * MS));
    }

    @Test void aWallHoldsTheTimeBack() {
        RangeTime.see(1, -1, false, 0);
        assertEquals(RangeTime.NONE, RangeTime.hit(1, 10 * MS));
        RangeTime.see(1, -1, true, 500 * MS);
        assertEquals(40, RangeTime.hit(1, 540 * MS));
    }

    @Test void neverBelowZeroAndNothingAfterTwoSeconds() {
        RangeTime.see(1, 9, true, 0);
        RangeTime.see(1, -1, true, 50 * MS);
        assertEquals(0, RangeTime.hit(1, 60 * MS));
        RangeTime.see(2, -1, true, 0);
        assertEquals(RangeTime.NONE, RangeTime.hit(2, 2100 * MS));
        assertEquals(RangeTime.NONE, RangeTime.hit(3, 0), "someone it hasn't seen");
    }
}
