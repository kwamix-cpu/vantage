package vantix.speed;

/** What a 16x16x16 piece of a chunk remembers about its blocks. */
public interface SectionNotes {
    /** Whether there may be a block in here that can be touched from the block next to it: a fence, a wall, a moving piston. */
    boolean vantix$reaching();

    /** Whether there may be water or lava in here. */
    boolean vantix$wet();
}
