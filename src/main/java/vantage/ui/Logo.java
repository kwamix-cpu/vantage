package vantage.ui;

import vantage.compat.Gfx;

/**
 * The Vantage logo: the pixel V with a plus above it, the same mark as the mod's icon and the name tag badge.
 * Drawn from the art below, so it's sharp at any size on every Minecraft version.
 */
public final class Logo {
    private static final String[] ART = {
            ".....#.....",
            "....###....",
            ".....#.....",
            "##.......##",
            "###.....###",
            ".###...###.",
            "..###.###..",
            "...#####...",
            "....###....",
            ".....#....."};

    public static final int WIDTH = 11, HEIGHT = 10;

    /** The art as runs: x, y, length, colour. */
    private static final int[] RUNS = runs();

    private static int[] runs() {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int y = 0; y < HEIGHT; y++)
            for (int x = 0; x < WIDTH; x++) {
                if (ART[y].charAt(x) != '#') continue;
                int from = x;
                while (x < WIDTH && ART[y].charAt(x) == '#') x++;
                java.util.Collections.addAll(out, from, y, x - from, 0xFFFFFFFF);
            }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    public static int widthFor(float size) { return Math.round(WIDTH * size / HEIGHT); }

    /** Draws the logo {@code size} pixels tall with its top-left corner at x, y. */
    public static void draw(Gfx g, int x, int y, float size, float alpha) {
        // from a texture made once for this size at the screen's real resolution, so its edges stay even at any scale
        float p = g.pixelScale();
        int W = Math.max(1, Math.round(widthFor(size) * p)), H = Math.max(1, Math.round(size * p));
        net.minecraft.resources.Identifier id = texture(W, H);
        if (id != null) {
            int a = Math.round(255 * Math.max(0f, Math.min(1f, alpha)));
            g.push();
            g.translate(x, y);
            g.scale(1 / p, 1 / p);
            g.blit(id, 0, 0, W, H, 0, 0, W, H, W, H, a << 24 | 0xFFFFFF);
            g.pop();
            return;
        }
        drawRuns(g, x, y, size, alpha);
    }

    /**
     * Draws the logo about {@code size} tall with its middle on a point given in half screen pixels. Every square
     * of the art is a whole number of pixels, odd or even as the point needs, so the logo is exactly centred across.
     */
    public static void drawCentred(Gfx g, int x2, int y2, float size, float alpha) {
        float p = g.pixelScale();
        int c = cell(size * p / HEIGHT, x2);
        g.push();
        g.scale(1 / p, 1 / p);
        g.translate((x2 - WIDTH * c) / 2, Math.floorDiv(y2 - HEIGHT * c, 2));
        draw(g, 0, 0, HEIGHT * c, alpha);
        g.pop();
    }

    /** The whole number nearest to {@code want} that is odd when {@code x2} is odd and even when it is even. */
    static int cell(float want, int x2) {
        int odd = x2 & 1;
        return Math.max(2 - odd, 2 * Math.round((want - odd) / 2) + odd);
    }

    private static final java.util.Map<Long, net.minecraft.resources.Identifier> TEXTURES = new java.util.HashMap<>();

    /** The logo scaled to W x H screen pixels (each pixel the average of the art under it), or null if it can't be made. */
    private static net.minecraft.resources.Identifier texture(int W, int H) {
        long key = (long) W << 32 | H;
        net.minecraft.resources.Identifier id = TEXTURES.get(key);
        if (id != null || TEXTURES.containsKey(key)) return id;
        try {
            int[] art = new int[WIDTH * HEIGHT];
            for (int i = 0; i < RUNS.length; i += 4)
                for (int dx = 0; dx < RUNS[i + 2]; dx++) {
                    int px = RUNS[i] + dx, py = RUNS[i + 1];
                    if (px >= 0 && px < WIDTH && py >= 0 && py < HEIGHT) art[py * WIDTH + px] = RUNS[i + 3];
                }
            int[] out = new int[W * H];
            final int SS = 4;   // samples per output pixel, per axis
            for (int oy = 0; oy < H; oy++)
                for (int ox = 0; ox < W; ox++) {
                    double sa = 0, sr = 0, sg = 0, sb = 0;
                    for (int sy = 0; sy < SS; sy++)
                        for (int sx = 0; sx < SS; sx++) {
                            int ax = (int) ((ox + (sx + 0.5) / SS) * WIDTH / W), ay = (int) ((oy + (sy + 0.5) / SS) * HEIGHT / H);
                            int c = art[Math.min(HEIGHT - 1, ay) * WIDTH + Math.min(WIDTH - 1, ax)];
                            double ca = (c >>> 24) / 255.0;
                            sa += ca; sr += ca * (c >> 16 & 0xFF); sg += ca * (c >> 8 & 0xFF); sb += ca * (c & 0xFF);
                        }
                    if (sa <= 0) continue;
                    int a = (int) Math.round(sa / (SS * SS) * 255);
                    out[oy * W + ox] = a << 24 | (int) Math.round(sr / sa) << 16 | (int) Math.round(sg / sa) << 8 | (int) Math.round(sb / sa);
                }
            id = Gfx.texture("logo_" + W + "x" + H, W, H, out);
        } catch (Throwable t) {
            id = null;
        }
        TEXTURES.put(key, id);
        return id;
    }

    /** One fill per run: only if the texture couldn't be made. */
    private static void drawRuns(Gfx g, int x, int y, float size, float alpha) {
        float k = size / HEIGHT;
        g.push();
        g.translate(x, y);
        g.scale(k, k);
        for (int i = 0; i < RUNS.length; i += 4) {
            int c = RUNS[i + 3];
            if (alpha < 1f) c = Math.round((c >>> 24) * Math.max(0f, alpha)) << 24 | (c & 0xFFFFFF);
            g.fill(RUNS[i], RUNS[i + 1], RUNS[i] + RUNS[i + 2], RUNS[i + 1] + 1, c);
        }
        g.pop();
    }
}
