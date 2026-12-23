package vantix.terrain;

/**
 * The order in which the sides of a section are stored: what may face anywhere in the middle and what's rarely seen
 * together far apart, so that what faces the camera is mostly in one piece. The groups are what may face anywhere,
 * then down, up, north, south, west and east.
 */
final class Facing {
    private Facing() {}

    static final int[] ORDER = {5, 3, 2, 0, 4, 6, 1};
    /** So many sides that can't be seen are drawn along if that saves a piece. */
    private static final int GAP = 12;

    interface Piece {
        void add(int from, int to);
    }

    /** Hands out the pieces to draw for a camera at that place in the section. Models may stick out a block. */
    static void pieces(int[] ends, double x, double y, double z, Piece out) {
        int seen = 1 | (y < 17 ? 2 : 0) | (y > -1 ? 4 : 0) | (z < 17 ? 8 : 0) | (z > -1 ? 16 : 0) | (x < 17 ? 32 : 0) | (x > -1 ? 64 : 0);
        int from = 0, to = 0, at = 0;
        for (int g = 0; g < 7; g++) {
            int end = ends[g];
            if (end > at && (seen >> ORDER[g] & 1) != 0) {
                if (to > from && at - to <= GAP) to = end;
                else {
                    if (to > from) out.add(from, to);
                    from = at;
                    to = end;
                }
            }
            at = end;
        }
        if (to > from) out.add(from, to);
    }
}
