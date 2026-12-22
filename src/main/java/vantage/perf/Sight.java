package vantage.perf;

/** Whether a box can be seen from a point: lines to points all over it, through blocks you can see past. No game classes. */
public final class Sight {
    private Sight() {}

    /** Whether the block at these coordinates is a full, solid cube nothing shows through. */
    public interface Blocks {
        boolean solid(int x, int y, int z);
    }

    /** Points at most this far apart, so a hole one block wide can't be missed. */
    private static final double GAP = 0.9;

    /** True when any point of the box can be seen. Boxes that would need too many points count as seen. */
    public static boolean seen(Blocks b, double cx, double cy, double cz, double x0, double y0, double z0, double x1, double y1, double z1) {
        if (cx >= x0 && cx <= x1 && cy >= y0 && cy <= y1 && cz >= z0 && cz <= z1) return true;
        int nx = steps(x1 - x0), ny = steps(y1 - y0), nz = steps(z1 - z0);
        if ((long) (nx + 1) * (ny + 1) * (nz + 1) > 150) return true;
        // the middle first: most things in the open are settled by one line
        if (clear(b, cx, cy, cz, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)) return true;
        for (int j = ny; j >= 0; j--) {
            for (int i = 0; i <= nx; i++) {
                for (int k = 0; k <= nz; k++) {
                    if (clear(b, cx, cy, cz, x0 + (x1 - x0) * i / nx, y0 + (y1 - y0) * j / ny, z0 + (z1 - z0) * k / nz)) return true;
                }
            }
        }
        return false;
    }

    private static int steps(double size) { return Math.max(1, (int) Math.ceil(size / GAP)); }

    /** Walks block by block from one point to the other. The block the first point is in never counts. */
    static boolean clear(Blocks b, double ax, double ay, double az, double bx, double by, double bz) {
        int x = floor(ax), y = floor(ay), z = floor(az);
        int ex = floor(bx), ey = floor(by), ez = floor(bz);
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double stepX = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx), stepY = dy == 0 ? Double.MAX_VALUE : Math.abs(1 / dy),
                stepZ = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double tx = dx == 0 ? Double.MAX_VALUE : (sx > 0 ? x + 1 - ax : ax - x) * stepX;
        double ty = dy == 0 ? Double.MAX_VALUE : (sy > 0 ? y + 1 - ay : ay - y) * stepY;
        double tz = dz == 0 ? Double.MAX_VALUE : (sz > 0 ? z + 1 - az : az - z) * stepZ;
        int left = Math.abs(ex - x) + Math.abs(ey - y) + Math.abs(ez - z);
        while (left-- > 0) {
            if (tx <= ty && tx <= tz) { x += sx; tx += stepX; }
            else if (ty <= tz) { y += sy; ty += stepY; }
            else { z += sz; tz += stepZ; }
            if (b.solid(x, y, z)) return false;
        }
        return true;
    }

    private static int floor(double v) { return (int) Math.floor(v); }
}
