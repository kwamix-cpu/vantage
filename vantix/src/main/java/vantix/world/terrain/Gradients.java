package vantix.world.terrain;

/** The noise that makes the terrain: the game's own numbers, worked out in one go instead of through a dozen small steps. */
public final class Gradients {
    private Gradients() {}

    /** The 16 directions of the game's noise, four numbers each. */
    private static final double[] G = {
            1, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, -1, -1, 0, 0,
            1, 0, 1, 0, -1, 0, 1, 0, 1, 0, -1, 0, -1, 0, -1, 0,
            0, 1, 1, 0, 0, -1, 1, 0, 0, 1, -1, 0, 0, -1, -1, 0,
            1, 1, 0, 0, 0, -1, 1, 0, -1, 1, 0, 0, 0, -1, -1, 0};

    /** @param fy the height that counts for the slopes, which old noise steps up; {@code ry} is the real one */
    public static double at(byte[] p, int x, int y, int z, double rx, double fy, double rz, double ry) {
        int x0 = p[x & 255], x1 = p[x + 1 & 255];
        int a = p[x0 + y & 255] + z, b = p[x0 + y + 1 & 255] + z, c = p[x1 + y & 255] + z, d = p[x1 + y + 1 & 255] + z;
        int h000 = (p[a & 255] & 15) << 2, h001 = (p[a + 1 & 255] & 15) << 2, h010 = (p[b & 255] & 15) << 2, h011 = (p[b + 1 & 255] & 15) << 2;
        int h100 = (p[c & 255] & 15) << 2, h101 = (p[c + 1 & 255] & 15) << 2, h110 = (p[d & 255] & 15) << 2, h111 = (p[d + 1 & 255] & 15) << 2;
        double[] g = G;
        double sx = rx - 1, sy = fy - 1, sz = rz - 1;
        double d000 = g[h000] * rx + g[h000 + 1] * fy + g[h000 + 2] * rz;
        double d100 = g[h100] * sx + g[h100 + 1] * fy + g[h100 + 2] * rz;
        double d010 = g[h010] * rx + g[h010 + 1] * sy + g[h010 + 2] * rz;
        double d110 = g[h110] * sx + g[h110 + 1] * sy + g[h110 + 2] * rz;
        double d001 = g[h001] * rx + g[h001 + 1] * fy + g[h001 + 2] * sz;
        double d101 = g[h101] * sx + g[h101 + 1] * fy + g[h101 + 2] * sz;
        double d011 = g[h011] * rx + g[h011 + 1] * sy + g[h011 + 2] * sz;
        double d111 = g[h111] * sx + g[h111 + 1] * sy + g[h111 + 2] * sz;
        double tx = rx * rx * rx * (rx * (rx * 6 - 15) + 10), ty = ry * ry * ry * (ry * (ry * 6 - 15) + 10), tz = rz * rz * rz * (rz * (rz * 6 - 15) + 10);
        double e00 = d000 + tx * (d100 - d000), e10 = d010 + tx * (d110 - d010), e01 = d001 + tx * (d101 - d001), e11 = d011 + tx * (d111 - d011);
        double f0 = e00 + ty * (e10 - e00), f1 = e01 + ty * (e11 - e01);
        return f0 + tz * (f1 - f0);
    }

    public static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    /** Keeps far away places from losing detail; nothing happens to numbers this side of 16 million. */
    public static double near(double v) {
        return v > -1.6E7 && v < 1.6E7 ? v : v - Math.floor(v / 3.3554432E7 + 0.5) * 3.3554432E7;
    }
}
