package vantix.memory;

import java.util.concurrent.TimeUnit;

/**
 * Sounds that have been played. The game keeps each one unpacked until resources reload; here the ones nothing has played
 * for a while are let go, and read again the next time.
 */
public final class Sounds {
    private Sounds() {}

    public static final long IDLE = TimeUnit.MINUTES.toNanos(5), LOOK_EVERY = TimeUnit.SECONDS.toNanos(30);

    /** A sound's data, which must stay for as long as any channel plays it. */
    public interface Buffer {
        void vantix$attach(int channels);

        boolean vantix$playing();
    }
}
