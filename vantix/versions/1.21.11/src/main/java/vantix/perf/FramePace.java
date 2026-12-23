package vantix.perf;

import java.util.concurrent.locks.LockSupport;

/** Waits for the next frame at a frame rate limit. The game's wait ends up to a few milliseconds late, so frames come unevenly. */
public final class FramePace {
    /** The end of the wait that isn't slept, because waking up isn't that exact. */
    private static final long AWAKE = 200_000, LATE = 1_200_000;
    private static long next;

    private FramePace() {}

    public static void wait(int fps) {
        long frame = 1_000_000_000L / fps, now = System.nanoTime();
        next += frame;
        // the first frame, one that took too long, or another limit
        if (next - now < -frame || next - now > frame) next = now + frame;
        for (long left; (left = next - System.nanoTime()) > 0; ) {
            if (left > LATE) LockSupport.parkNanos(left - LATE);
            else if (left > AWAKE) LockSupport.parkNanos(50_000);
            else Thread.onSpinWait();
        }
    }
}
