package vantix.speed;

/** Where a chest, furnace, hopper and so on is in the world's list of blocks to run, and whether it's left out for now. */
public interface Bed {
    /** Leaves it out until it's woken, and says so. */
    boolean vantix$asleep(long now);

    void vantix$wake();
}
