package vantix.speed;

/**
 * Biomes are kept per 4x4x4 blocks, and a block takes the biome of the one of the eight around it that's nearest after
 * each has been moved a bit by the world's seed. Most of the eight are too far away to win however they're moved, so only
 * the others are worked out, nearest first.
 */
public final class BiomeCorner {
    private BiomeCorner() {}

    /** For each of the 64 places in a 4x4x4 piece: the corners, nearest first, and how near each can come at best. */
    private static final byte[] ORDER = new byte[64 * 8];
    private static final double[] LEAST = new double[64 * 8];

    static {
        for (int at = 0; at < 64; at++) {
            double[] least = new double[8];
            Integer[] order = new Integer[8];
            for (int c = 0; c < 8; c++) {
                order[c] = c;
                least[c] = least((at & 3) - (c & 4)) + least((at >> 2 & 3) - (c & 2) * 2) + least((at >> 4) - (c & 1) * 4);
            }
            java.util.Arrays.sort(order, java.util.Comparator.comparingDouble(c -> least[c]));
            for (int i = 0; i < 8; i++) {
                ORDER[at * 8 + i] = (byte) (int) order[i];
                // a hair less, so that rounding never matters
                LEAST[at * 8 + i] = least[order[i]] - 1e-9;
            }
        }
    }

    /** How near a corner can come along one direction. It's moved by at most 0.45. */
    private static double least(int blocks) {
        double d = Math.max(0, Math.abs(blocks / 4.0) - 0.45);
        return d * d;
    }

    /** The corner whose biome the block has: 4 for the next one along x, 2 along y and 1 along z. */
    public static int of(long seed, int x, int y, int z) {
        x -= 2;
        y -= 2;
        z -= 2;
        int at = (x & 3 | (y & 3) << 2 | (z & 3) << 4) * 8;
        double dx = (x & 3) / 4.0, dy = (y & 3) / 4.0, dz = (z & 3) / 4.0, best = Double.POSITIVE_INFINITY;
        x >>= 2;
        y >>= 2;
        z >>= 2;
        int found = 0;
        for (int i = at; i < at + 8 && LEAST[i] <= best; i++) {
            int c = ORDER[i], nx = c >> 2, ny = c >> 1 & 1, nz = c & 1;
            long r = next(next(next(seed, x + nx), y + ny), z + nz);
            r = next(next(next(r, x + nx), y + ny), z + nz);
            double mx = moved(r);
            r = next(r, seed);
            double my = moved(r), mz = moved(next(r, seed));
            double ax = dx - nx + mx, ay = dy - ny + my, az = dz - nz + mz, far = az * az + ay * ay + ax * ax;
            if (far < best || far == best && c < found) {
                best = far;
                found = c;
            }
        }
        return found;
    }

    private static long next(long r, long by) { return r * (r * 6364136223846793005L + 1442695040888963407L) + by; }

    private static double moved(long r) { return ((r >> 24 & 1023) / 1024.0 - 0.5) * 0.9; }
}
