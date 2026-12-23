package vantix.perf;

import java.util.Arrays;

/** The frames of the last five seconds, for the average and the slowest ones. */
public final class FrameTimes {
    private static final long SECOND = 1_000_000_000L, KEPT = 5 * SECOND, HALF = SECOND / 2;

    /** When each frame ended, as a ring that grows with the FPS. */
    private long[] ends = new long[1024], sorted = new long[1024];
    private int first, count;
    private long worked;

    public double now, average, low1, low01;

    /** After a break: how long the last frame took isn't known. */
    public void rest() { count = 0; }

    /** True when the numbers are new, which is twice a second. */
    public boolean frame(long time) {
        if (count == ends.length) {
            long[] more = new long[count * 2];
            for (int i = 0; i < count; i++) more[i] = at(i);
            ends = more;
            sorted = new long[count * 2];
            first = 0;
        }
        ends[first + count++ & ends.length - 1] = time;
        while (count > 2 && time - at(0) > KEPT) {
            first = first + 1 & ends.length - 1;
            count--;
        }
        if (time - worked < HALF || count < 2) return false;
        worked = time;
        int frames = count - 1, recent = 0;
        for (int i = 0; i < frames; i++) {
            sorted[i] = at(i + 1) - at(i);
            if (time - at(i + 1) <= HALF) recent++;
        }
        now = recent == 0 ? 0 : recent * (double) SECOND / Math.max(1, time - at(frames - recent));
        average = frames * (double) SECOND / Math.max(1, time - at(0));
        Arrays.sort(sorted, 0, frames);
        low1 = slowest(frames, 100);
        low01 = slowest(frames, 1000);
        return true;
    }

    private long at(int i) { return ends[first + i & ends.length - 1]; }

    /** The FPS over the slowest one in this many. */
    private double slowest(int frames, int in) {
        int n = Math.ceilDiv(frames, in);
        long sum = 0;
        for (int i = frames - n; i < frames; i++) sum += sorted[i];
        return n * (double) SECOND / Math.max(1, sum);
    }
}
