package vantage.badge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Brings a picture down to 256 colours that suit it, so it's quick to send without losing dots. */
final class Colors {
    private Colors() {}

    private static final int MOST = 256, BITS = 6, KEYS = 1 << BITS * 3 + 3;   // see-through needs fewer steps
    /** Which dots of each 4 x 4 go a bit up or down, so two colours beside each other look like the one between them. */
    private static final int[] MESH = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

    /** Colours next to each other: from and to are places in the list of keys. spread: how much splitting it would help. */
    private record Box(int from, int to, int channel, double spread) {}

    /** The same picture (ARGB) with at most 256 colours. mix: how far dots may go to blend colours into each other, 0 for not at all. */
    static int[] fewer(int[] px, int w, int mix) {
        int[] many = new int[KEYS];
        long[][] sum = new long[4][KEYS];
        for (int c : px) {
            int k = key(c);
            many[k]++;
            for (int i = 0; i < 4; i++) sum[i][k] += c >>> i * 8 & 255;
        }
        int n = 0;
        int[] keys = new int[KEYS];
        for (int k = 0; k < KEYS; k++) if (many[k] > 0) keys[n++] = k;
        float[][] mean = new float[4][KEYS];
        for (int j = 0; j < n; j++) for (int i = 0; i < 4; i++) mean[i][keys[j]] = (float) sum[i][keys[j]] / many[keys[j]];

        List<Box> boxes = new ArrayList<>(List.of(box(keys, 0, n, many, mean)));
        while (boxes.size() < MOST) {   // always the one where it helps most
            Box b = boxes.stream().max(Comparator.comparingDouble(Box::spread)).orElseThrow();
            if (b.spread <= 0) break;
            float[] by = mean[b.channel];
            int[] sorted = Arrays.stream(keys, b.from, b.to).boxed().sorted(Comparator.comparingDouble(k -> by[k])).mapToInt(Integer::intValue).toArray();
            System.arraycopy(sorted, 0, keys, b.from, sorted.length);
            double all = 0, middle = 0;
            for (int k : sorted) { all += many[k]; middle += (double) many[k] * by[k]; }
            middle /= all;
            int at = b.from + 1;
            while (at < b.to - 1 && by[keys[at]] <= middle) at++;
            boxes.remove(b);
            boxes.add(box(keys, b.from, at, many, mean));
            boxes.add(box(keys, at, b.to, many, mean));
        }

        int[] list = new int[boxes.size()];
        for (int round = 0; round < 4; round++) {   // every colour goes to the nearest one, which moves to the middle of what it got
            double[][] c = new double[list.length][5];
            for (int b = 0; b < list.length; b++) for (int j = boxes.get(b).from; round == 0 && j < boxes.get(b).to; j++) add(c[b], many, sum, keys[j]);
            if (round > 0) for (int j = 0; j < n; j++) { int k = keys[j]; add(c[near(list, mean[0][k], mean[1][k], mean[2][k], mean[3][k])], many, sum, k); }
            for (int b = 0; b < list.length; b++) if (c[b][4] > 0) { list[b] = 0; for (int i = 0; i < 4; i++) list[b] |= (int) Math.round(c[b][i] / c[b][4]) << i * 8; }
        }
        int[] now = new int[KEYS], out = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            if (mix > 0 && c >>> 24 == 255) {
                int by = Math.round((MESH[i / w % 4 * 4 + i % w % 4] - 7.5f) / 16 * mix);
                c = 0xFF000000 | up(c >> 16 & 255, by) << 16 | up(c >> 8 & 255, by) << 8 | up(c & 255, by);
            }
            int k = key(c);
            if (now[k] == 0) now[k] = near(list, c & 255, c >> 8 & 255, c >> 16 & 255, c >>> 24) + 1;
            out[i] = list[now[k] - 1];
        }
        return out;
    }

    private static int up(int v, int by) { return Math.max(0, Math.min(255, v + by)); }

    private static void add(double[] to, int[] many, long[][] sum, int k) {
        for (int i = 0; i < 4; i++) to[i] += sum[i][k];
        to[4] += many[k];
    }

    private static int near(int[] list, float b, float g, float r, float a) {
        int best = 0;
        float least = Float.MAX_VALUE;
        for (int i = 0; i < list.length; i++) {
            int c = list[i];
            float db = (c & 255) - b, dg = (c >> 8 & 255) - g, dr = (c >> 16 & 255) - r, da = (c >>> 24) - a, d = 0.7f * db * db + 1.5f * dg * dg + dr * dr + 2 * da * da;
            if (d < least) { least = d; best = i; }
        }
        return best;
    }

    private static int key(int c) {
        if (c >>> 24 == 0) return 0;   // see-through is one colour
        return c >>> 29 << 18 | (c >> 18 & 63) << 12 | (c >> 10 & 63) << 6 | c >> 2 & 63;
    }

    private static Box box(int[] keys, int from, int to, int[] many, float[][] mean) {
        double most = 0;
        int channel = 0;
        for (int i = 0; i < 4; i++) {
            double all = 0, s = 0, sq = 0;
            for (int j = from; j < to; j++) { double m = many[keys[j]], v = mean[i][keys[j]]; all += m; s += m * v; sq += m * v * v; }
            double spread = to - from < 2 ? 0 : (sq - s * s / all) * (i == 1 ? 1.5 : i == 0 ? 0.7 : 1);   // green shows most, blue least
            if (spread > most + 1e-6) { most = spread; channel = i; }
        }
        return new Box(from, to, channel, most);
    }
}
