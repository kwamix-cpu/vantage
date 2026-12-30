package vantage.ui;

import java.util.stream.IntStream;

/**
 * Makes a picture exactly as big as the screen, filling it. Left to the graphics card, a bigger picture loses lines and a smaller one
 * turns into blocks. This weighs six dots each way for every dot (Lanczos), and gives edges back a little of what growing takes.
 */
final class Fit {
    private Fit() {}

    /** old: RGB, w x h. Cuts off what doesn't fit the shape tw x th, as evenly as it can. */
    static int[] cover(int[] old, int w, int h, int tw, int th) {
        double k = Math.min(w / (double) tw, h / (double) th);   // dots of the picture for one of the screen
        if (w == tw && h == th) return old;
        int[] px = k < 1 ? smoothBlocks(old, w, h) : old;
        double left = (w - tw * k) / 2, top = (h - th * k) / 2;
        Weights across = new Weights(w, tw, k, left), down = new Weights(h, th, k, top);
        float[] wide = new float[tw * h * 3];
        IntStream.range(0, h).parallel().forEach(y -> {
            for (int x = 0; x < tw; x++) {
                float r = 0, g = 0, b = 0;
                for (int i = 0, at = x * across.n; i < across.n; i++, at++) {
                    int c = px[y * w + across.from[at]];
                    float s = across.share[at];
                    r += (c >> 16 & 255) * s;
                    g += (c >> 8 & 255) * s;
                    b += (c & 255) * s;
                }
                int o = (y * tw + x) * 3;
                wide[o] = r;
                wide[o + 1] = g;
                wide[o + 2] = b;
            }
        });
        float[] out = new float[tw * th * 3];
        IntStream.range(0, th).parallel().forEach(y -> {
            for (int i = 0, at = y * down.n; i < down.n; i++, at++) {
                int from = down.from[at] * tw * 3, to = y * tw * 3;
                float s = down.share[at];
                for (int x = 0; x < tw * 3; x++) out[to + x] += wide[from + x] * s;
            }
        });
        float sharpen = k >= 1 ? 0.15f : (float) Math.min(0.6, 0.25 + 0.25 * (1 / k - 1));
        int step = Math.max(1, (int) Math.round(1 / k / 1.5));   // as wide as the blur is
        int[] done = new int[tw * th];
        IntStream.range(0, th).parallel().forEach(y -> {
            int up = Math.max(0, y - step) * tw, dn = Math.min(th - 1, y + step) * tw;
            for (int x = 0; x < tw; x++) {
                int l = Math.max(0, x - step), r = Math.min(tw - 1, x + step), c = 0xFF;
                for (int q = 0; q < 3; q++) {
                    float v = out[(y * tw + x) * 3 + q], a = out[(up + x) * 3 + q], b = out[(dn + x) * 3 + q], d = out[(y * tw + l) * 3 + q], e = out[(y * tw + r) * 3 + q];
                    float s = v + (v - (a + b + d + e) / 4) * sharpen;
                    // never past what's beside it, or edges get a bright line around them
                    s = Math.max(Math.min(v, Math.min(Math.min(a, b), Math.min(d, e))), Math.min(Math.max(v, Math.max(Math.max(a, b), Math.max(d, e))), s));
                    c = c << 8 | Math.max(0, Math.min(255, Math.round(s)));
                }
                done[y * tw + x] = c;
            }
        });
        return done;
    }

    /** A JPG saved small has a grid of 8 x 8 squares in it that growing makes easy to see. Where there is one, the steps between squares are evened out. */
    static int[] smoothBlocks(int[] px, int w, int h) {
        if (w < 32 || h < 32) return px;
        int[] out = px.clone();
        if (grid(px, w, h, 1, w)) for (int y = 0; y < h; y++) for (int x = 8; x + 3 < w; x += 8) soften(out, y * w + x, 1);
        if (grid(px, w, h, w, 1)) for (int y = 8; y + 3 < h; y += 8) for (int x = 0; x < w; x++) soften(out, y * w + x, w);
        return out;
    }

    /** Whether the steps between squares are bigger than the ones inside them. step: to the next dot this way, along: the other way. */
    private static boolean grid(int[] px, int w, int h, int step, int along) {
        int len = step == 1 ? w : h, lines = step == 1 ? h : w;
        long edge = 0, inside = 0, edges = 0, insides = 0;
        for (int l = 0; l < lines; l += 3) for (int i = 1; i < len; i++) {
            int at = l * along + i * step, d = Math.abs((px[at] >> 8 & 255) - (px[at - step] >> 8 & 255));
            if (d > 24) continue;   // something in the picture
            if (i % 8 == 0) { edge += d; edges++; }
            else if (i % 8 == 4) { inside += d; insides++; }
        }
        return edges > 0 && insides > 0 && edge / (double) edges > 1.12 * inside / insides + 0.02;
    }

    /** Spreads a small step between at - step and at over three dots on both sides. A big one belongs to the picture. */
    private static void soften(int[] px, int at, int step) {
        int[] p = {px[at - 3 * step], px[at - 2 * step], px[at - step], px[at], px[at + step], px[at + 2 * step]};
        for (int c = 0; c <= 16; c += 8) {
            int d = (p[3] >> c & 255) - (p[2] >> c & 255), a = Math.abs((p[1] >> c & 255) - (p[2] >> c & 255)), b = Math.abs((p[4] >> c & 255) - (p[3] >> c & 255));
            if (Math.abs(d) > 14 || a > 6 || b > 6) return;
        }
        for (int i = 0; i < 6; i++) {
            int now = 0xFF;
            for (int c = 16; c >= 0; c -= 8) {
                float d = (p[3] >> c & 255) - (p[2] >> c & 255), move = i < 3 ? d * (i + 0.5f) / 6 : -d * (5.5f - i) / 6;
                now = now << 8 | Math.max(0, Math.min(255, Math.round((p[i] >> c & 255) + move)));
            }
            px[at + (i - 3) * step] = now;
        }
    }

    /** For each new dot, which old ones it's made of and how much of each. */
    private static final class Weights {
        final int n;
        final int[] from;
        final float[] share;

        Weights(int old, int now, double k, double start) {
            double wide = Math.max(1, k), reach = 3 * wide;
            n = (int) Math.ceil(reach) * 2 + 1;
            from = new int[now * n];
            share = new float[now * n];
            for (int i = 0; i < now; i++) {
                double mid = start + (i + 0.5) * k - 0.5, sum = 0;
                int first = (int) Math.floor(mid) - n / 2;
                double[] s = new double[n];
                for (int j = 0; j < n; j++) sum += s[j] = lanczos((first + j - mid) / wide);
                for (int j = 0; j < n; j++) {
                    from[i * n + j] = Math.max(0, Math.min(old - 1, first + j));
                    share[i * n + j] = (float) (s[j] / sum);
                }
            }
        }

        private static double lanczos(double x) {
            if (Math.abs(x) < 1e-9) return 1;
            if (Math.abs(x) >= 3) return 0;
            double p = Math.PI * x;
            return 3 * Math.sin(p) * Math.sin(p / 3) / (p * p);
        }
    }
}
