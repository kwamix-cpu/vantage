package vantix.speed;

import org.jspecify.annotations.Nullable;

/** A block with contents that can be left out while there's nothing for it to do, until something about it changes. */
public interface Rests extends Stamped {
    /** Asks to be left out from the next tick on. */
    void vantix$rest();

    /** Whether it asked since the last time. */
    boolean vantix$tired();

    /** Where it now sleeps. */
    void vantix$lie(Bed bed);

    /** Wakes it without having changed. The number is the game time of the last tick it slept through. */
    default void vantix$woke(long last) {}

    void vantix$wake();

    void vantix$watch(Idle who);

    void vantix$unwatch(Idle who);

    /** The one behind an entry of the world's list. */
    interface Entry {
        @Nullable Object vantix$entity();
    }
}
