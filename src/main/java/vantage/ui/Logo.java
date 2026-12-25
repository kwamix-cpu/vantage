package vantage.ui;

import vantage.compat.Gfx;

/**
 * The Vantage logo: a folded V with a four-pointed star above it, the same mark as the mod's icon and the name tag
 * badge. It's drawn from its shape at the screen's real resolution, so its edges are smooth at any size (1.3.14-beta.19;
 * pixel art before).
 */
public final class Logo {
    /** The board the shape is made on. The star fills the top 30, the V the rest. */
    private static final int WIDTH = 110, HEIGHT = 100;
    private static final double SLOPE = 70 / 55.0, NOTCH = 70.7;
    private static final int LIGHT = 0xFFFFFF, FOLD = 0xC7CDE3;

    private Logo() {}

    /** The colour of the logo at a point of the board (without alpha), or -1 outside it. */
    static int at(double x, double y) {
        double side = Math.abs(x - WIDTH / 2.0);
        if (y < 30) {
            double up = Math.abs(y - 15);
            return side < 15 && Math.pow(side / 15, 0.72) + Math.pow(up / 15, 0.72) <= 1 ? LIGHT : -1;
        }
        if (y > HEIGHT - SLOPE * side || y < NOTCH - SLOPE * side) return -1;
        return x > WIDTH / 2.0 ? FOLD : LIGHT;
    }

    public static int widthFor(float size) { return Math.round(WIDTH * size / HEIGHT); }

    /** Draws the logo {@code size} pixels tall with its top-left corner at x, y. */
    public static void draw(Gfx g, int x, int y, float size, float alpha) {
        float p = g.pixelScale();
        g.push();
        g.translate(x, y);
        g.scale(1 / p, 1 / p);
        blit(g, 0, 0, Math.max(1, Math.round(widthFor(size) * p)), Math.max(1, Math.round(size * p)), alpha);
        g.pop();
    }

    /**
     * Draws the logo about {@code size} tall with its middle on a point given in half screen pixels. It's made an odd
     * or even number of pixels wide and tall, as the point needs, so it's exactly centred.
     */
    public static void drawCentred(Gfx g, int x2, int y2, float size, float alpha) {
        float p = g.pixelScale();
        int h = matching(size * p, y2), w = matching(size * p * WIDTH / HEIGHT, x2);
        g.push();
        g.scale(1 / p, 1 / p);
        blit(g, (x2 - w) / 2, (y2 - h) / 2, w, h, alpha);
        g.pop();
    }

    /** The whole number nearest to {@code want} that is odd when {@code x2} is odd and even when it is even. */
    static int matching(float want, int x2) {
        int odd = x2 & 1;
        return Math.max(2 - odd, 2 * Math.round((want - odd) / 2) + odd);
    }

    /** In screen pixels, from a texture made once for this size. */
    private static void blit(Gfx g, int x, int y, int w, int h, float alpha) {
        net.minecraft.resources.Identifier id = texture(w, h);
        if (id == null) return;
        int a = Math.round(255 * Math.max(0f, Math.min(1f, alpha)));
        g.blit(id, x, y, w, h, 0, 0, w, h, w, h, a << 24 | 0xFFFFFF);
    }

    private static final java.util.Map<Long, net.minecraft.resources.Identifier> TEXTURES = new java.util.HashMap<>();

    private static net.minecraft.resources.Identifier texture(int w, int h) {
        long key = (long) w << 32 | h;
        net.minecraft.resources.Identifier id = TEXTURES.get(key);
        if (id != null || TEXTURES.containsKey(key)) return id;
        try {
            id = Gfx.texture("logo_" + w + "x" + h, w, h, pixels(w, h));
        } catch (Throwable t) {
            vantage.Vantage.LOG.warn("The logo couldn't be made", t);
        }
        TEXTURES.put(key, id);
        return id;
    }

    /** The logo as w x h ARGB pixels: each one the average of the shape under it. */
    static int[] pixels(int w, int h) {
        final int n = h < 100 ? 8 : 5;   // samples per pixel, per axis
        int[] out = new int[w * h];
        for (int py = 0; py < h; py++)
            for (int px = 0; px < w; px++) {
                int hits = 0, r = 0, gr = 0, b = 0;
                for (int sy = 0; sy < n; sy++)
                    for (int sx = 0; sx < n; sx++) {
                        int c = at((px + (sx + 0.5) / n) * WIDTH / w, (py + (sy + 0.5) / n) * HEIGHT / h);
                        if (c < 0) continue;
                        hits++;
                        r += c >> 16 & 0xFF;
                        gr += c >> 8 & 0xFF;
                        b += c & 0xFF;
                    }
                if (hits > 0) out[py * w + px] = Math.round(255f * hits / (n * n)) << 24 | r / hits << 16 | gr / hits << 8 | b / hits;
            }
        return out;
    }
}
