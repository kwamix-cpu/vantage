package vantix.world.gen;

/** The game stops at a render distance of 32 chunks. */
public final class Farther {
    /** The game sends the distance as one signed byte, so it has to stay below 128. */
    public static final int MOST = 96;

    private Farther() {}
}
