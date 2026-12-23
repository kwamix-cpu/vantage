package vantix.terrain;

import vantix.draw.Moving;

/** What the drawing of chunks needs to know of how they were built. In this version each section keeps its own place, which the graphics card looks up. */
public final class Region {
    private Region() {}

    static final int MASK = 0;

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
    }
}
