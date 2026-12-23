package vantix.draw;

/** Counts the pictures the game has made. The graphics card is never more than three behind: the game waits for it then. */
public final class Frames {
    private Frames() {}

    /** What was last used this many pictures ago is no longer in use. */
    public static final int DONE = 4;

    private static long now;

    public static long now() { return now; }

    public static void next() { now++; }
}
