package vantage.combat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InstantHitsTest {
    private static final long MS = 1_000_000L;

    @BeforeEach void start() { InstantHits.forget(); }

    @Test void theServersCopyIsSkippedOnce() {
        assertTrue(InstantHits.early(1, 0));
        assertTrue(InstantHits.answered(1, 80 * MS));
        assertFalse(InstantHits.answered(1, 90 * MS), "the next one is someone else's or new");
        assertFalse(InstantHits.answered(2, 90 * MS));
    }

    @Test void aLateAnswerShowsAgain() {
        InstantHits.early(1, 0);
        assertFalse(InstantHits.answered(1, 3000 * MS));
    }

    @Test void nothingShowsInTheirHitCooldown() {
        assertTrue(InstantHits.early(1, 0));
        assertFalse(InstantHits.early(1, 400 * MS));
        assertTrue(InstantHits.early(2, 400 * MS), "someone else");
        assertFalse(InstantHits.early(1, 625 * MS), "the server hasn't answered the first one");
        assertTrue(InstantHits.answered(1, 630 * MS));
        assertTrue(InstantHits.early(1, 640 * MS));
    }

    @Test void anotherHitsResultDoesntCount() {
        InstantHits.begin();
        int before = InstantHits.current();
        InstantHits.begin();
        assertTrue(InstantHits.early(1, 0));
        InstantHits.result(1, before, HitReg.REG_GHOST);
        assertTrue(InstantHits.answered(1, 80 * MS), "still waiting for its own answer");
    }

    @Test void itStopsWhereHitsDontCount() {
        for (int i = 0; i < 2; i++) {
            InstantHits.begin();
            assertTrue(InstantHits.early(1, i * 1000 * MS));
            InstantHits.result(1, InstantHits.current(), HitReg.REG_GHOST);
        }
        assertFalse(InstantHits.early(1, 5000 * MS));
        InstantHits.result(1, InstantHits.current(), HitReg.REG_OK);
        assertTrue(InstantHits.early(1, 6000 * MS));
    }
}
