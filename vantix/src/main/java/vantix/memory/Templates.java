package vantix.memory;

import java.util.concurrent.TimeUnit;

/**
 * The structures the game has loaded to build villages, mineshafts and the like. The game keeps them all until the world
 * closes; here the ones that haven't been used for a while are dropped, and read from their file again if they're needed.
 */
public interface Templates {
    long IDLE = TimeUnit.MINUTES.toNanos(2);

    void vantix$dropIdle();

    interface Template {
        void vantix$use(long time);

        /** Whether it is still what its file says and hasn't been used since a time. */
        boolean vantix$idleSince(long time);
    }
}
