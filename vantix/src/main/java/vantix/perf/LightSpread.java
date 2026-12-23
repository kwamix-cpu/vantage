package vantix.perf;

import vantix.config.Prefs;

/**
 * ScalableLux works out all new light at once. When a lot of blocks change that's one long frame, so here a frame gets a
 * share of it and the rest follows in the next ones. Not when you break a block yourself: that light is there right away.
 */
public final class LightSpread {
    private static final long SHARE = 2_000_000, LATEST = 50_000_000;
    private static long began, waiting;
    private static boolean ticked, now, late;

    private LightSpread() {}

    /** This frame also has a tick to do, so its light waits for the next one. */
    public static void tick() { ticked = true; }

    /** You broke something. */
    public static void now() { now = true; }

    public static void begin() {
        began = System.nanoTime();
        late = now || waiting != 0 && began - waiting > LATEST;
        now = false;
    }

    /** Whether the next part is for a later frame. */
    public static boolean waits() {
        if (late || !Prefs.Performance.LIGHT_SPREAD.on() || !Performance.onMain()) return false;
        if (!ticked && System.nanoTime() - began < SHARE) return false;
        if (waiting == 0) waiting = began;
        return true;
    }

    /** A frame is over. With nothing left the wait is too. */
    public static void end(boolean left) {
        ticked = false;
        if (!left || late) waiting = 0;
    }
}
