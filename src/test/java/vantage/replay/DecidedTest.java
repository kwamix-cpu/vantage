package vantage.replay;

import org.junit.jupiter.api.Test;
import vantage.data.FightRecord;

import static org.junit.jupiter.api.Assertions.*;

class DecidedTest {
    private static FightRecord fight(int... kinds) {
        FightRecord f = new FightRecord();
        f.et = new int[kinds.length];
        f.ek = new byte[kinds.length];
        for (int i = 0; i < kinds.length; i++) {
            f.et[i] = i * 500;
            f.ek[i] = (byte) kinds[i];
        }
        return f;
    }

    @Test void theBiggestRunsAreNamedInTheOrderTheyHappened() {
        var m = Decided.moments(fight(0, 0, 0, 1, 1, 1, 1, 3, 0, 0, 0, 0, 0, 1, 0, 0, 0), 2);
        assertEquals(2, m.size());
        assertEquals("They hit you 4 times in a row.", m.get(0).text());
        assertEquals(1500, m.get(0).at());
        assertEquals("You hit them 5 times in a row after a jump reset.", m.get(1).text());
        assertEquals(4000, m.get(1).at());
    }

    @Test void missesDontEndARunAndShortOnesArentNamed() {
        assertEquals("You hit them 3 times in a row.", Decided.moments(fight(0, 2, 0, 2, 0), 3).get(0).text());
        assertTrue(Decided.moments(fight(0, 0, 1, 1, 0), 3).isEmpty());
        assertTrue(Decided.moments(new FightRecord(), 3).isEmpty());
    }

    @Test void theNumbersCompareBothSides() {
        FightRecord f = fight(0, 0, 1, 1, 1);
        f.hitsDealt = 2;
        f.taken = 3;
        var rows = Decided.rows(f);
        assertEquals(new Decided.Row("Hits", "2", "3", -1), rows.get(0));
        assertEquals(new Decided.Row("Longest run", "2", "3", -1), rows.get(1));
    }
}
