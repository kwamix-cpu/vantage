package vantix.terrain;

/** Off to have the game build its chunks, to compare the two. */
public final class Switch {
    private Switch() {}

    public static volatile boolean on = true;
    /** The corners counted from the section and in the order of the blocks, as the game has them. */
    public static volatile boolean plain;
}
