package vantix.vk;

import java.util.Arrays;

/**
 * Finds out while playing which of two ways gives more pictures a second here. It looks at the way in use, then the other
 * one, then the first again, so that walking into a busier place doesn't decide it.
 */
public final class Trial {
    private static final int LOOK = 96, SETTLE = 12, SOON = 1500, MOST = 48_000;
    /** The other way has to win by this much. */
    private static final double BETTER = 0.98;

    private final long[] times = new long[LOOK];
    private final long[] middle = new long[3];
    private boolean on = true;
    private int step = -1, frames, rest = SOON / 5, pause = SOON;
    private long last;
    /** The one that's looking. Two at once would get in each other's way. */
    private static volatile Trial busy;

    public boolean on() { return on; }

    /** A picture was finished at this time. */
    public void frame(long now) {
        long took = now - last;
        last = now;
        if (step < 0) {
            if (++frames < rest) return;
            Trial other = busy;
            if (other != null && other != this && now - other.last < 1_000_000_000L) return;
            busy = this;
            step = 0;
            frames = 0;
            return;
        }
        int at = frames++ - SETTLE;
        if (at < 0) return;
        times[at] = took;
        if (at < LOOK - 1) return;
        Arrays.sort(times);
        middle[step] = times[LOOK / 2];
        frames = 0;
        if (step < 2) {
            on = !on;
            step++;
            return;
        }
        step = -1;
        if (busy == this) busy = null;
        boolean change = middle[1] < (middle[0] + middle[2]) / 2 * BETTER;
        if (change) on = !on;
        pause = change ? SOON : Math.min(pause * 2, MOST);
        rest = pause;
    }

    /** Something else was shown in between, or the window changed. */
    public void again() {
        if (step == 1) on = !on;
        step = -1;
        if (busy == this) busy = null;
        frames = 0;
        rest = pause = SOON / 5;
    }
}
