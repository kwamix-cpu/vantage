package vantage.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HitQualityTest {
    @Test void aHitThatReadsThreeIsAThreeBlockHit() {
        assertEquals(HitQuality.THREE_BLOCK, HitQuality.grade(true, false, false, 2.996, 3.0));
        assertEquals(HitQuality.NORMAL, HitQuality.grade(true, false, false, 2.994, 3.0));
        assertEquals(HitQuality.THREE_BLOCK_SPRINT, HitQuality.grade(true, false, true, 2.95, 2.95));
    }
}
