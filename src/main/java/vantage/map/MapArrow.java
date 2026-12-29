package vantage.map;

import net.minecraft.resources.Identifier;
import vantage.compat.Gfx;

/** You on the map: a white arrow with a dark edge that points the way you look. Drawn once for each of 64 directions. */
final class MapArrow {
    private MapArrow() {}

    private static final int SIDE = 48, WAYS = 64;
    private static final Identifier[] MADE = new Identifier[WAYS];

    /** The arrow around (cx, cy), {@code size} high. yaw as the game has it: 0 is south, which is down. */
    static void draw(Gfx g, float cx, float cy, float size, float yaw) {
        int i = way(yaw);
        if (MADE[i] == null) MADE[i] = Gfx.texture("map_arrow_" + i, SIDE, SIDE, picture(i * Math.PI * 2 / WAYS));
        g.push();
        g.translate(cx - size / 2, cy - size / 2);
        g.scale(size / SIDE, size / SIDE);
        g.blit(MADE[i], 0, 0, SIDE, SIDE, 0, 0, SIDE, SIDE, SIDE, SIDE, 0xFFFFFFFF);
        g.pop();
    }

    static int way(float yaw) { return Math.floorMod(Math.round(yaw / 360f * WAYS), WAYS); }

    static int[] picture(double turn) {
        int[] out = new int[SIDE * SIDE];
        double sin = Math.sin(turn), cos = Math.cos(turn);
        int fine = 3;
        for (int y = 0; y < SIDE; y++)
            for (int x = 0; x < SIDE; x++) {
                int white = 0, dark = 0;
                for (int s = 0; s < fine * fine; s++) {
                    double px = (x + (s % fine + 0.5) / fine) / SIDE * 2 - 1, py = (y + (s / fine + 0.5) / fine) / SIDE * 2 - 1;
                    // back into the arrow's own space, where it points down
                    double u = px * cos + py * sin, v = -px * sin + py * cos;
                    if (in(u, v, 0)) white++;
                    else if (in(u, v, 0.16)) dark++;
                }
                int all = fine * fine, a = (white + dark) * 255 / all, l = white + dark == 0 ? 0 : 255 * white / (white + dark);
                out[y * SIDE + x] = a << 24 | Math.max(l, 10) << 16 | Math.max(l, 17) << 8 | Math.max(l, 28);
            }
        return out;
    }

    /** Inside a kite with a notch in its tail, {@code more} bigger all round. */
    private static boolean in(double u, double v, double more) {
        double tip = 0.78 + more, tail = -0.62 - more, wide = 0.56 + more, notch = -0.28 - more * 0.6;
        if (v > tip || v < tail) return false;
        double side = wide * (tip - v) / (tip - tail);
        return Math.abs(u) <= side && v >= notch + (tail - notch) * Math.abs(u) / wide;
    }
}
