package vantix.terrain;

import net.minecraft.client.renderer.chunk.VisibilitySet;

/** What a section hides: boxes of it that are full of solid blocks. It goes along with which of its sides can be seen from which. */
public final class Walls extends VisibilitySet {
    private static final int[] NONE = {}, FULL = {box(0, 0, 0, 4, 4, 4)};

    /** Whether a block fills all of its place. The ones right beside the section can be asked about too. */
    interface Solid {
        boolean at(int x, int y, int z);
    }

    /**
     * Boxes, counted in fours of blocks. See {@link #box}. Above that a bit for each side that goes on in solid blocks,
     * down, up, north, south, west and east: the box isn't really over there.
     */
    int[] solid = NONE;
    /** Where the first and the last corner of it is. Nothing is drawn of it while the first is after the last. */
    float x0 = 1, y0, z0, x1 = 0, y1, z1;

    /** The last answer it was hidden in, of those with an even number and of the others. One is in use while the next is made. */
    int even, odd;

    static int box(int x0, int y0, int z0, int x1, int y1, int z1) { return x0 | y0 << 3 | z0 << 6 | x1 << 9 | y1 << 12 | z1 << 15; }

    boolean drawn() { return x0 <= x1; }

    /** Looks for them in cells that are full, see {@link #boxes}. */
    void find(long cells, Solid blocks) {
        solid = boxes(cells);
        if (solid == FULL) solid = FULL.clone();
        for (int i = 0; i < solid.length; i++) {
            int b = solid[i], x0 = (b & 7) * 4, y0 = (b >> 3 & 7) * 4, z0 = (b >> 6 & 7) * 4, x1 = (b >> 9 & 7) * 4, y1 = (b >> 12 & 7) * 4, z1 = (b >> 15 & 7) * 4;
            if (all(blocks, x0, y0 - 1, z0, x1, y0, z1)) b |= 1 << 18;
            if (all(blocks, x0, y1, z0, x1, y1 + 1, z1)) b |= 1 << 19;
            if (all(blocks, x0, y0, z0 - 1, x1, y1, z0)) b |= 1 << 20;
            if (all(blocks, x0, y0, z1, x1, y1, z1 + 1)) b |= 1 << 21;
            if (all(blocks, x0 - 1, y0, z0, x0, y1, z1)) b |= 1 << 22;
            if (all(blocks, x1, y0, z0, x1 + 1, y1, z1)) b |= 1 << 23;
            solid[i] = b;
        }
    }

    private static boolean all(Solid blocks, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) for (int x = x0; x < x1; x++) if (!blocks.at(x, y, z)) return false;
        return true;
    }

    /** Makes room for a corner of what's drawn. */
    void corner(float x, float y, float z) {
        if (!drawn()) {
            x0 = x1 = x;
            y0 = y1 = y;
            z0 = z1 = z;
            return;
        }
        if (x < x0) x0 = x; else if (x > x1) x1 = x;
        if (y < y0) y0 = y; else if (y > y1) y1 = y;
        if (z < z0) z0 = z; else if (z > z1) z1 = z;
    }

    /** Finds the boxes in 64 cells, each of them 4 blocks wide: x, then z, then y. As few and as big ones as it easily can. */
    static int[] boxes(long cells) {
        if (cells == 0) return NONE;
        if (cells == -1) return FULL;
        int[] out = new int[32];
        int n = 0;
        while (cells != 0) {
            int best = 0, from = Long.numberOfTrailingZeros(cells), x = from & 3, z = from >> 2 & 3, y = from >> 4, size = 0;
            long taken = 0;
            // from the first cell on, the box with the most in it
            for (int w = 1; x + w <= 4; w++) {
                for (int d = 1; z + d <= 4; d++) {
                    for (int h = 1; y + h <= 4; h++) {
                        if (w * d * h <= size) continue;
                        long in = cells(x, y, z, w, h, d);
                        if ((cells & in) != in) break;
                        size = w * d * h;
                        best = box(x, y, z, x + w, y + h, z + d);
                        taken = in;
                    }
                }
            }
            cells &= ~taken;
            out[n++] = best;
        }
        return java.util.Arrays.copyOf(out, n);
    }

    private static long cells(int x, int y, int z, int w, int h, int d) {
        long row = (1L << w) - 1 << x, out = 0;
        for (int j = y; j < y + h; j++) for (int k = z; k < z + d; k++) out |= row << (j << 4 | k << 2);
        return out;
    }
}
