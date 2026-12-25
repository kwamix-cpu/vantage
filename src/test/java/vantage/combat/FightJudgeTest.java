package vantage.combat;

import org.junit.jupiter.api.Test;
import vantage.combat.FightJudge.Verdict;
import vantage.combat.KillText.Says;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Killing the player you're fighting is a win, dying to them is a loss, anything else is over with no result. */
class FightJudgeTest {
    private static final long T = 1_000_000;

    private static FightJudge fight(long you, long they) {
        FightJudge j = new FightJudge();
        if (you >= 0) j.youHurtThem(T - you);
        if (they >= 0) j.theyHurtYou(T - they);
        return j;
    }

    @Test
    void deathsGoToWhoeverHurtLast() {
        assertEquals(Verdict.WIN, fight(100, 500).theyDied(T));
        assertEquals(Verdict.LOSS, fight(100, 500).youDied(T));
        assertEquals(Verdict.LOSS, fight(-1, 0).youDied(T));          // killed without ever hitting back
        assertEquals(Verdict.WIN, fight(9000, 100).theyDied(T));       // knocked into the void, or burned
        assertEquals(Verdict.OVER, fight(16000, 16000).theyDied(T));   // long after the last hit
        assertEquals(Verdict.OVER, fight(16000, 16000).youDied(T));
        assertEquals(Verdict.OVER, fight(100, -1).youDied(T));         // you fell, they never touched you
    }

    @Test
    void someoneElsesKillIsNobodysResult() {
        FightJudge j = fight(3000, 3000);
        j.otherHurtThem(T - 100);
        assertEquals(Verdict.OVER, j.theyDied(T));
        j.otherHurtYou(T - 100, "Bob");
        assertEquals(Verdict.OVER, j.youDied(T));
        j.youHurtThem(T);
        assertEquals(Verdict.WIN, j.theyDied(T));
        // a message naming both of you always counts
        assertEquals(Verdict.WIN, j.text(Says.YOU_KILLED_THEM, T));
        assertEquals(Verdict.LOSS, j.text(Says.THEY_KILLED_YOU, T));
        assertEquals(Verdict.OVER, j.text(Says.THEY_DIED_TO_OTHER, T));
    }

    @Test
    void duelTitles() {
        assertEquals(Verdict.WIN, fight(200, 900).text(Says.YOU_WON, T));
        assertEquals(Verdict.LOSS, fight(900, 200).text(Says.YOU_LOST, T));
        assertEquals(Verdict.NONE, fight(20000, 200).text(Says.YOU_WON, T));   // about something else
    }

    @Test
    void leaving() {
        FightJudge j = fight(3000, 3000);
        assertEquals(Verdict.OVER, j.text(Says.THEY_LEFT, T));
        assertEquals(Verdict.OVER, j.text(Says.YOU_WON, T + 200));     // the server hands you the win: not a kill
        assertEquals(Verdict.OVER, j.roundReset(T + 300, 20, 20));
        FightJudge k = fight(100, 3000);                                // your hit, then gone at once (moved to the lobby)
        k.theyLeft(T);
        assertEquals(Verdict.WIN, k.text(Says.YOU_WON, T + 200));
    }

    @Test
    void roundsWithoutADeath() {
        assertEquals(Verdict.WIN, fight(50, 4000).roundReset(T, 6, 5));
        assertEquals(Verdict.LOSS, fight(4000, 50).roundReset(T, 5, 6));
        assertEquals(Verdict.LOSS, fight(50, 100).roundReset(T, 3, 12));
        assertEquals(Verdict.WIN, fight(100, 50).roundReset(T, 12, 3));
        assertEquals(Verdict.NONE, fight(4000, 4000).roundReset(T, 12, 3)); // moved long after the last hit
        assertEquals(Verdict.OVER, fight(100, 4000).roundReset(T, 20, 20)); // full health: stopped, not killed
        assertEquals(Verdict.WIN, fight(100, 4000).roundReset(T, 20, -1));  // their health is hidden
        // the hit that killed you is hidden too, so your own hit looks like the last one: not a win
        assertEquals(Verdict.OVER, fight(50, 600).roundReset(T, 5, -1));
        assertEquals(Verdict.OVER, fight(50, 2500).roundReset(T, 4, 6));
    }
}
