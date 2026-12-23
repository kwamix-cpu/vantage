package vantix.terrain;

import vantix.draw.Moving;

/**
 * Chunks are built with their corners counted from the start of the region they're in, 8 sections long each way.
 * That's all that was different from one to the next, so all of a region can be drawn with one call.
 */
public final class Region {
    private Region() {}

    static final int MASK = 127;

    /** What a built section keeps for drawing it. */
    public interface Kept {
        /** For each kind of layer how many quads there are up to the end of each group, see {@link Builder}. Null when the game built it. */
        int[][] vantix$groups();

        void vantix$groups(int[][] groups);

        /** The animated textures in it. */
        Moving[] vantix$moving();

        void vantix$moving(Moving[] moving);

        /** What it hides, and where in it something is drawn. Null when the game built it. */
        default Walls vantix$walls() { return null; }

        /** Where the corners of each layer are, and the order to draw them in if it isn't the usual one. */
        Shelf.Place[] vantix$corners();

        Shelf.Place[] vantix$orders();
    }
}
