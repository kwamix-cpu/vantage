package vantage.ui;

import vantage.compat.Gfx;

/**
 * The logo (2.0.0): an O that is also Vantage's V. Its left side is white, its right side is the northern lights and
 * flares out at the top like one of Aurora's ribbons, they meet in a point below, and the star sits in the gap above. It's
 * drawn from its shape at the screen's real resolution, so its edges are smooth at any size.
 */
public final class Logo {
    /** The board the shape is made on. */
    private static final int WIDTH = 100, HEIGHT = 104;
    /** Where the two sides meet, as a share of the width: the middle of the star and the tip under it. */
    public static final double MIDDLE = 0.5;
    private static final double FOLD = WIDTH * MIDDLE;
    private static final int LIGHT = 0xFFFFFF, CYAN = 0x22C3E6, MINT = 0x62EFC1, VIOLET = 0x8F9BFF;

    /** The outlines of the two sides, from the tip up the outside and back down the inside. */
    private static final double[][] LEFT = outline(new double[][]{
            {50, 104, 22, 88, 2, 70, 2, 47}, {2, 47, 2, 29, 13, 17, 31, 14}, {31, 14, 22, 23, 18, 33, 18, 46}, {18, 46, 18, 61, 31, 73, 50, 84.5}});
    private static final double[][] RIGHT = outline(new double[][]{
            {50, 104, 78, 88, 98, 70, 98, 47}, {98, 47, 98, 30, 90, 20, 98, 3}, {98, 3, 85, 9, 74, 12, 67, 14}, {67, 14, 78, 23, 82, 33, 82, 46}, {82, 46, 82, 61, 69, 73, 50, 84.5}});

    private Logo() {}

    private static double[][] outline(double[][] curves) {
        java.util.List<double[]> p = new java.util.ArrayList<>();
        for (double[] c : curves) for (int i = 0; i < 24; i++) {
            double t = i / 23.0, u = 1 - t;
            p.add(new double[]{u * u * u * c[0] + 3 * u * u * t * c[2] + 3 * u * t * t * c[4] + t * t * t * c[6],
                    u * u * u * c[1] + 3 * u * u * t * c[3] + 3 * u * t * t * c[5] + t * t * t * c[7]});
        }
        return p.toArray(new double[0][]);
    }

    private static boolean inside(double[][] p, double x, double y) {
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++)
            if (p[i][1] > y != p[j][1] > y && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
        return in;
    }

    /** The colour of the logo at a point of the board (without alpha), or -1 outside it. */
    static int at(double x, double y) {
        double side = Math.abs(x - FOLD), up = Math.abs(y - 14);
        if (side < 14 && up < 14 && Math.pow(side / 14, 0.66) + Math.pow(up / 14, 0.66) <= 1) return LIGHT;
        if (x <= FOLD) return inside(LEFT, x, y) ? LIGHT : -1;
        if (!inside(RIGHT, x, y)) return -1;
        // cyan at the tip, mint along the side, violet where it flares
        double t = Math.max(0, Math.min(1, ((x - 50) * 38 + (104 - y) * 98) / (38 * 38 + 98 * 98)));
        return 0xFFFFFF & (t < 0.5 ? Theme.mix(CYAN, MINT, (float) (t / 0.5)) : Theme.mix(MINT, VIOLET, (float) ((t - 0.5) / 0.5)));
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
     * Draws the logo about {@code size} tall with the point where its sides meet above a point given in half screen pixels, and the point in the
     * middle of its height. The star and the tip sit straight over that point.
     */
    public static void drawCentred(Gfx g, int x2, int y2, float size, float alpha) {
        float p = g.pixelScale();
        int h = matching(size * p, y2), w = matching(size * p * WIDTH / HEIGHT, x2);
        g.push();
        g.scale(1 / p, 1 / p);
        blit(g, (int) Math.round(x2 / 2.0 - w * MIDDLE), (y2 - h) / 2, w, h, alpha);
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
