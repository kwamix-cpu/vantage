package vantix.terrain;

import java.util.Arrays;

/**
 * Finds the sections that are behind hills and walls. It looks from the camera all around, along lines that are closer
 * together than most pixels, and goes from the nearest sections to the farthest. Each notes on which lines its solid
 * blocks are, and one that's only on lines that something is on already can't be seen. Turning the camera changes
 * nothing about it, only moving does. Only one thread at a time may use one of it.
 */
final class Cover {
    /** Lines all around, and up and down between one down and one up for each block ahead. */
    static final int AROUND = 4096, UP = 1024;
    private static final int WORDS = UP / 64;
    private static final float TURN = (float) (AROUND / (2 * Math.PI));
    /** Closer sections than this can always be seen, and walls hide nothing when they're closer than that. */
    private static final float NEAR = 8, CLOSE = 1;
    /** How far apart lines are at most, for each block away: half of that has to be left at the edges of walls. */
    private static final float APART = 0.00125f;
    /** How far the camera may move while an answer is used, at most. A wall is only known to go on for a block. */
    static final float MOST = 0.7f;
    private static final int STEPS = 256;

    private static final float[] OVER_X = new float[AROUND], OVER_Z = new float[AROUND];

    static {
        for (int i = 0; i < AROUND; i++) {
            OVER_X[i] = (float) (1 / Math.cos(i / (double) TURN));
            OVER_Z[i] = (float) (1 / Math.sin((i + 1e-3) / (double) TURN));
        }
    }

    private final long[] lines = new long[AROUND * WORDS];
    private int[] order = new int[0];
    private final int[] starts = new int[STEPS + 1];

    /** For the box asked about last: the first and last line all around. */
    private float first, last;
    private float nearest, farthest;

    /** The sections to look at, counted from the one the camera is in. */
    int count;
    int[] at = new int[0];
    Walls[] walls = new Walls[0];
    private int before;
    private boolean changed;

    /** Starts over with the sections. */
    void start() {
        before = count;
        count = 0;
        changed = false;
    }

    /** Whether they aren't the same as the last time. */
    boolean changed() { return changed || count != before; }

    void forget() {
        Arrays.fill(walls, null);
        count = 0;
    }

    void add(int x, int y, int z, Walls what) {
        if (count == at.length) {
            int size = Math.max(1024, count * 2);
            at = Arrays.copyOf(at, size);
            walls = Arrays.copyOf(walls, size);
        }
        int where = x + 512 | y + 512 << 10 | z + 512 << 20;
        if (at[count] != where || walls[count] != what) changed = true;
        at[count] = where;
        walls[count++] = what;
    }

    /**
     * Notes the number of the answer at the sections that can't be seen, and says how many those are.
     * Looks from a place in the section in the middle. The camera may be up to the slack away from it when the answer is
     * used: each wall is taken to be that much smaller all around, and then what's hidden from here is so from there too.
     */
    int look(float eyeX, float eyeY, float eyeZ, float slack, int answer) {
        int hidden = 0;
        Arrays.fill(lines, 0);
        sort();
        for (int k = 0; k < count; k++) {
            int i = order[k], where = at[i];
            float x = ((where & 1023) - 512) * 16 - eyeX, y = ((where >> 10 & 1023) - 512) * 16 - eyeY, z = ((where >>> 20) - 512) * 16 - eyeZ;
            Walls w = walls[i];
            boolean covered = w.drawn() ? covered(x + w.x0, y + w.y0, z + w.z0, x + w.x1, y + w.y1, z + w.z1) : covered(x, y, z, x + 16, y + 16, z + 16);
            if (covered) {
                if ((answer & 1) == 0) w.even = answer; else w.odd = answer;
                hidden++;
                continue;
            }
            float less = slack + (float) Math.sqrt(Math.max(x * x, (x + 16) * (x + 16)) + Math.max(z * z, (z + 16) * (z + 16))) * APART;
            if (less > 1) continue;
            for (int b : w.solid)
                cover(x + (b & 7) * 4 + less(b, 22, less), y + (b >> 3 & 7) * 4 + less(b, 18, less), z + (b >> 6 & 7) * 4 + less(b, 20, less),
                        x + (b >> 9 & 7) * 4 - less(b, 23, less), y + (b >> 12 & 7) * 4 - less(b, 19, less), z + (b >> 15 & 7) * 4 - less(b, 21, less));
        }
        return hidden;
    }

    private static float less(int box, int side, float less) { return (box >> side & 1) != 0 ? 0 : less; }

    /** By how many sections lie between. Along any line from the camera that only ever grows. */
    private void sort() {
        if (order.length < count) order = new int[at.length];
        Arrays.fill(starts, 0);
        for (int i = 0; i < count; i++) starts[steps(at[i]) + 1]++;
        for (int i = 0; i < STEPS; i++) starts[i + 1] += starts[i];
        for (int i = 0; i < count; i++) order[starts[steps(at[i])]++] = i;
    }

    private static int steps(int where) {
        return Math.min(STEPS - 1, Math.abs((where & 1023) - 512) + Math.abs((where >> 10 & 1023) - 512) + Math.abs((where >>> 20) - 512));
    }

    /** Finds which lines around a box is on, and how far it is. False when it's too close. */
    private boolean around(float x0, float z0, float x1, float z1) {
        float nx = Math.max(0, Math.max(x0, -x1)), nz = Math.max(0, Math.max(z0, -z1));
        nearest = (float) Math.sqrt(nx * nx + nz * nz);
        if (nearest < 1) return false;
        float fx = Math.max(-x0, x1), fz = Math.max(-z0, z1);
        farthest = (float) Math.sqrt(fx * fx + fz * fz);
        // the two corners at the sides, by which of the eight places around it the camera is in
        float ax, az, bx, bz;
        if (z0 > 0) {
            ax = x1; az = x1 > 0 ? z0 : z1;
            bx = x0; bz = x0 < 0 ? z0 : z1;
        } else if (z1 < 0) {
            ax = x0; az = x0 < 0 ? z1 : z0;
            bx = x1; bz = x1 > 0 ? z1 : z0;
        } else if (x0 > 0) {
            ax = x0; az = z0;
            bx = x0; bz = z1;
        } else {
            ax = x1; az = z1;
            bx = x1; bz = z0;
        }
        first = (float) Math.atan2(az, ax) * TURN;
        last = (float) Math.atan2(bz, bx) * TURN;
        if (last < first) last += AROUND;
        return true;
    }

    private boolean covered(float x0, float y0, float z0, float x1, float y1, float z1) {
        if (!around(x0, z0, x1, z1) || nearest < NEAR) return false;
        float low = y0 / (y0 < 0 ? nearest : farthest), high = y1 / (y1 > 0 ? nearest : farthest);
        int bottom = (int) Math.floor((low + 1) * (UP / 2f) - 1), top = (int) Math.ceil((high + 1) * (UP / 2f) + 1);
        if (bottom < 0 || top >= UP) return false;
        int w0 = bottom >> 6, w1 = top >> 6;
        long m0 = -1L << bottom, m1 = -1L >>> 63 - (top & 63);
        if (w0 == w1) m0 = m1 &= m0;
        for (int i = (int) Math.floor(first - 1), end = (int) Math.ceil(last + 1); i <= end; i++) {
            int row = (i & AROUND - 1) * WORDS;
            if ((lines[row + w0] & m0) != m0 || (lines[row + w1] & m1) != m1) return false;
            for (int j = w0 + 1; j < w1; j++) if (lines[row + j] != -1) return false;
        }
        return true;
    }

    private void cover(float x0, float y0, float z0, float x1, float y1, float z1) {
        if (!around(x0, z0, x1, z1) || farthest < CLOSE) return;
        for (int i = (int) Math.ceil(first - 0.01f), end = (int) Math.floor(last + 0.01f); i <= end; i++) {
            int a = i & AROUND - 1;
            float ox = OVER_X[a], oz = OVER_Z[a];
            float px = x0 * ox, qx = x1 * ox, pz = z0 * oz, qz = z1 * oz;
            float in = Math.max(Math.max(Math.min(px, qx), Math.min(pz, qz)), CLOSE), out = Math.min(Math.max(px, qx), Math.max(pz, qz));
            if (in > out + 1e-2f) continue;
            float low = y0 / (y0 < 0 ? in : out), high = y1 / (y1 > 0 ? in : out);
            int bottom = Math.max(0, (int) Math.ceil((low + 1) * (UP / 2f) - 0.501f)), top = Math.min(UP - 1, (int) Math.floor((high + 1) * (UP / 2f) - 0.499f));
            if (bottom > top) continue;
            int row = a * WORDS, w0 = bottom >> 6, w1 = top >> 6;
            long m0 = -1L << bottom, m1 = -1L >>> 63 - (top & 63);
            if (w0 == w1) {
                lines[row + w0] |= m0 & m1;
            } else {
                lines[row + w0] |= m0;
                for (int j = w0 + 1; j < w1; j++) lines[row + j] = -1;
                lines[row + w1] |= m1;
            }
        }
    }
}
