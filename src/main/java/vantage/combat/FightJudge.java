package vantage.combat;

/**
 * Who won one fight. The rule: you killed the player you're fighting = WIN, you died to them = LOSS, anything
 * else (they left, you left, someone else or the ground got the kill) = OVER, saved as Ended.
 *
 * It keeps who hurt whom last, so a death can be given to the right player. No Minecraft classes, so every case
 * is covered by plain tests (FightJudgeTest). Times are in milliseconds.
 */
public final class FightJudge {
    public enum Verdict { NONE, WIN, LOSS, OVER }

    /** How long after the last hurt a death still belongs to whoever did it. */
    static final long CREDIT_MS = 15000;
    /** Results in chat and titles come this soon after someone left mean the leaver gave up, not that they died. */
    static final long LEFT_MS = 10000;
    /** A hit this close before they vanished could have been the kill. */
    static final long LAST_HIT_MS = 1500;

    private static final long NEVER = Long.MIN_VALUE / 2;

    private long youHurtThem = NEVER, theyHurtYou = NEVER, otherHurtThem = NEVER, otherHurtYou = NEVER, theyLeft = NEVER;
    private String otherWhoHurtYou;

    public void youHurtThem(long now) { youHurtThem = Math.max(youHurtThem, now); }

    public void theyHurtYou(long now) { theyHurtYou = Math.max(theyHurtYou, now); }

    /** Another player hurt your opponent. */
    public void otherHurtThem(long now) { otherHurtThem = Math.max(otherHurtThem, now); }

    /** Another player hurt you. */
    public void otherHurtYou(long now, String who) {
        otherHurtYou = Math.max(otherHurtYou, now);
        otherWhoHurtYou = who;
    }

    public long lastYouHurtThem() { return youHurtThem; }

    public long lastTheyHurtYou() { return theyHurtYou; }

    public long lastOtherHurtYou() { return otherHurtYou; }

    /** The third player who hurt you last, or null. */
    public String otherWhoHurtYou() { return otherWhoHurtYou; }

    /** The opponent left the server, or gave up. */
    public void theyLeft(long now) { theyLeft = now; }

    public boolean leftBefore(long now) { return now - theyLeft <= LEFT_MS; }

    /** They died: your kill if you were the last player to hurt them. */
    public Verdict theyDied(long now) {
        return now - youHurtThem <= CREDIT_MS && youHurtThem >= otherHurtThem ? Verdict.WIN : Verdict.OVER;
    }

    /** You died: a loss if they were the last player to hurt you. */
    public Verdict youDied(long now) {
        return now - theyHurtYou <= CREDIT_MS && theyHurtYou >= otherHurtYou ? Verdict.LOSS : Verdict.OVER;
    }

    /** What a line of text means for this fight. */
    public Verdict text(KillText.Says says, long now) {
        return switch (says) {
            case NOTHING -> Verdict.NONE;
            case YOU_KILLED_THEM -> Verdict.WIN;
            case THEY_KILLED_YOU -> Verdict.LOSS;
            case THEY_DIED -> theyDied(now);
            case YOU_DIED -> youDied(now);
            case THEY_DIED_TO_OTHER, YOU_DIED_TO_OTHER -> Verdict.OVER;
            case YOU_WON -> {
                // they left and the server gave you the win: nobody was killed, unless your hit came right before
                if (leftBefore(now)) yield theyLeft - youHurtThem <= LAST_HIT_MS && theyLeft >= youHurtThem ? theyDied(now) : Verdict.OVER;
                yield now - youHurtThem <= CREDIT_MS ? Verdict.WIN : Verdict.NONE;
            }
            case YOU_LOST -> now - theyHurtYou <= CREDIT_MS ? Verdict.LOSS : Verdict.NONE;
            case THEY_LEFT -> {
                theyLeft(now);
                yield Verdict.OVER;
            }
        };
    }

    /**
     * Both of you were moved at once and nothing said who won (a round ended without a death). The last hit decides
     * when only one of you was hit just before; when both were, the one with much less health lost, and else it's OVER
     * until a message says more. Whoever hit last says nothing: a server that hides the death also hides the hit that
     * killed you, so your own hit would always look like the last one.
     *
     * @param mine   your health just before, in half-hearts
     * @param theirs theirs, or -1 when the server hides it
     */
    public Verdict roundReset(long now, float mine, float theirs) {
        if (leftBefore(now)) return Verdict.OVER;
        boolean youHit = now - youHurtThem <= LAST_HIT_MS, theyHit = now - theyHurtYou <= (mine <= 8 ? 2 * LAST_HIT_MS : LAST_HIT_MS);
        if (!youHit && !theyHit) return Verdict.NONE;
        // a hit that ended the round took most of what was left; nobody dies from 14 hearts
        boolean theyCould = youHit && (theirs < 0 || theirs <= 14), youCould = theyHit && mine <= 14;
        if (theyCould && !youCould) return Verdict.WIN;
        if (youCould && !theyCould) return Verdict.LOSS;
        if (!theyCould) return Verdict.OVER;
        if (theirs >= 0 && Math.abs(mine - theirs) >= 5) return mine < theirs ? Verdict.LOSS : Verdict.WIN;
        return Verdict.OVER;
    }
}
