package vantage.ui;

/** Halves pictures. */
public final class Shrink {
    private Shrink() {}

    /** ARGB, half as wide and high. See-through dots don't count for the colour, but one with only those keeps theirs. */
    public static int[] half(int[] px, int w, int h) {
        int nw = w / 2, nh = h / 2;
        int[] out = new int[nw * nh];
        for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) {
            int i = y * 2 * w + x * 2, a = 0, r = 0, g = 0, b = 0, n = 0;
            int c0 = px[i], c1 = px[i + 1], c2 = px[i + w], c3 = px[i + w + 1];
            boolean none = (c0 | c1 | c2 | c3) >>> 24 == 0;
            for (int j = 0; j < 4; j++) {
                int c = j == 0 ? c0 : j == 1 ? c1 : j == 2 ? c2 : c3, see = none ? 1 : c >>> 24;
                a += c >>> 24;
                n += see;
                r += (c >> 16 & 255) * see;
                g += (c >> 8 & 255) * see;
                b += (c & 255) * see;
            }
            out[y * nw + x] = (a + 2) / 4 << 24 | r / n << 16 | g / n << 8 | b / n;
        }
        return out;
    }
}
