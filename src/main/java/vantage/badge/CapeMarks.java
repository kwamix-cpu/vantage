package vantage.badge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The symbols and letters of a cape, drawn from outlines so they stay smooth at any size and angle (1.3.15-beta.10). */
final class CapeMarks {
    private CapeMarks() {}

    /** A shape to stamp on a cape: how much of it covers each dot. ratio: its width for a height of 1. */
    record Mask(int w, int h, float ratio, byte[] a) {
        /** How much of the shape is at u, v (0 to 1 across it), from 0 to 1. */
        float at(float u, float v) {
            float x = u * w - 0.5f, y = v * h - 0.5f;
            int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
            float fx = x - x0, fy = y - y0;
            return ((dot(x0, y0) * (1 - fx) + dot(x0 + 1, y0) * fx) * (1 - fy) + (dot(x0, y0 + 1) * (1 - fx) + dot(x0 + 1, y0 + 1) * fx) * fy) / 255f;
        }

        private int dot(int x, int y) { return x < 0 || y < 0 || x >= w || y >= h ? 0 : a[y * w + x] & 255; }
    }

    /** A shape gone soft, for its glow or shadow. It's bigger than the shape by this much of its width and height on each side. */
    record Soft(Mask m, float overX, float overY) {
        float at(float u, float v) { return m.at((u + overX) / (1 + 2 * overX), (v + overY) / (1 + 2 * overY)); }
    }

    private record SoftKey(Mask m, int step) {}

    private static final Map<SoftKey, Soft> SOFT = new ConcurrentHashMap<>();

    /** far: how far it reaches, for a height of 1. */
    static Soft soft(Mask m, float far) {
        int step = Math.max(1, Math.min(60, Math.round(far * 20)));
        if (SOFT.size() > 200) SOFT.clear();
        return SOFT.computeIfAbsent(new SoftKey(m, step), k -> {
            int h = 40, w = Math.max(4, Math.min(400, Math.round(h * m.ratio))), r = Math.max(1, Math.round(h * step / 20f / 3)), pad = r * 3 + 1, fw = w + pad * 2, fh = h + pad * 2;
            float[] a = new float[fw * fh];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) a[(y + pad) * fw + x + pad] = m.at((x + 0.5f) / w, (y + 0.5f) / h);
            for (int i = 0; i < 3; i++) { a = blur(a, fw, fh, r, 1, fw); a = blur(a, fh, fw, r, fw, 1); }
            byte[] out = new byte[a.length];
            for (int i = 0; i < out.length; i++) out[i] = (byte) Math.round(Math.max(0, Math.min(1, a[i])) * 255);
            return new Soft(new Mask(fw, fh, (float) fw / fh, out), (float) pad / w, (float) pad / h);
        });
    }

    /** The average of what's within r on lines of n dots, one step apart. */
    private static float[] blur(float[] a, int n, int lines, int r, int step, int next) {
        float[] out = new float[a.length];
        for (int l = 0; l < lines; l++) {
            float sum = 0;
            int from = l * next;
            for (int i = 0; i < Math.min(n, r); i++) sum += a[from + i * step];
            for (int i = 0; i < n; i++) {
                if (i + r < n) sum += a[from + (i + r) * step];
                if (i - r - 1 >= 0) sum -= a[from + (i - r - 1) * step];
                out[from + i * step] = sum / (2 * r + 1);
            }
        }
        return out;
    }

    /**
     * Each symbol in a 24 x 24 box, as parts with ; between them. M x y, L x y, C (a curve) and Z draw an outline, O x y r is a
     * circle, S w x y x y ... is a round line of that width. In front of a part: - cuts it out, X also draws it mirrored,
     * R6 draws it six times around the middle.
     */
    private static final Map<String, String> SYMBOLS = new LinkedHashMap<>();
    static {
        SYMBOLS.put("Vantage", "M0.8 3 L7.4 3 L12 14.2 L16.6 3 L23.2 3 L14.7 21.5 L9.3 21.5 Z");
        SYMBOLS.put("Star", "M12 1 L15.1 8.6 L23.2 9.2 L17 14.5 L18.9 22.4 L12 18.1 L5.1 22.4 L7 14.5 L0.8 9.2 L8.9 8.6 Z");
        SYMBOLS.put("Heart", "M12 21.8 C4 15.6 1 12 1 7.7 C1 4.3 3.6 2.2 6.6 2.2 C9 2.2 11 3.5 12 5.6 C13 3.5 15 2.2 17.4 2.2 C20.4 2.2 23 4.3 23 7.7 C23 12 20 15.6 12 21.8 Z");
        SYMBOLS.put("Crown", "M2.4 17.6 L1.2 6.5 L7 11.5 L12 3.2 L17 11.5 L22.8 6.5 L21.6 17.6 Z;M2.5 19 L21.5 19 L21.5 22 L2.5 22 Z;X O1.7 5.6 1.5;O12 3 1.7;-O12 14.4 1.4;-X O6.6 14.8 1;");
        SYMBOLS.put("Sword", "M22.8 1.2 L22.2 6.4 L10.6 17.2 L6.8 13.4 L17.6 1.8 Z;-S0.6 19.8 4.2 9.8 14.2;S2.2 4.4 11.6 12.4 19.6;S2.6 7.4 16.6 3.8 20.2;O2.9 21.1 1.9");
        SYMBOLS.put("Shield", "M12 1 C15 3 18.5 4 22 4 C22.4 12.5 19.5 19 12 23 C4.5 19 1.6 12.5 2 4 C5.5 4 9 3 12 1 Z;-M12 4 C14.3 5.3 16.8 6.2 19.5 6.4 C19.4 12.5 17.2 17.2 12 20.3 Z");
        SYMBOLS.put("Lightning", "M14.8 0.8 L3.8 13.6 L10.8 13.6 L8.2 23.2 L20.4 9.4 L12.9 9.4 Z");
        SYMBOLS.put("Skull", "M12 1.5 C5.5 1.5 2 6 2 11 C2 14.5 3.7 16.6 6 17.8 L6 21 C6 22 6.7 22.5 7.5 22.5 L16.5 22.5 C17.3 22.5 18 22 18 21 L18 17.8 C20.3 16.6 22 14.5 22 11 C22 6 18.5 1.5 12 1.5 Z;-X O7.8 11.3 2.6;-M12 14 L13.6 17 L10.4 17 Z;-X S1 10 19.8 10 23.5");
        SYMBOLS.put("Flame", "M12.5 0.8 C13.5 6 19.7 8.5 19.7 15 C19.7 19.8 16.3 23.2 12 23.2 C7.7 23.2 4.3 19.8 4.3 15.3 C4.3 12.3 6 10.2 7.5 8.5 C7.8 10.5 8.6 11.6 9.8 12 C9.2 8 10 4 12.5 0.8 Z;-M12.3 13.5 C13 15.5 15.3 16.5 15.3 18.6 C15.3 20.4 13.9 21.4 12.1 21.4 C10.2 21.4 8.9 20.3 8.9 18.5 C8.9 16.7 11.3 15.8 12.3 13.5 Z");
        SYMBOLS.put("Moon", "M15.5 2 C9.5 1.3 2.8 5.5 2.8 12.3 C2.8 18.7 8 22.6 13 22.6 C17 22.6 20 20.5 21.6 17.4 C15 19.5 10.5 16 10.5 11 C10.5 7 12.5 4 15.5 2 Z");
        SYMBOLS.put("Diamond", "M6 3 L18 3 L23 9.3 L12 22 L1 9.3 Z;-S0.8 2 9.5 22 9.5;-X S0.8 7.8 9.5 12 21.4;-X S0.8 7.8 9.5 10 3");
        SYMBOLS.put("Snowflake", "R6 S1.7 12 12 12 1.6;R6 S1.4 12 6.6 8.8 3.8;R6 S1.4 12 6.6 15.2 3.8");
        SYMBOLS.put("Creeper", "X M4 4 L10 4 L10 10 L4 10 Z;M9 10 L15 10 L15 13 L18 13 L18 21.5 L15 21.5 L15 18 L9 18 L9 21.5 L6 21.5 L6 13 L9 13 Z");
        SYMBOLS.put("Swords", "X M1 1 L5.4 1.8 L18 15.6 L15.6 18 L1.8 5.4 Z;X S2.2 13.4 19.4 19.4 13.4;X S2.4 17 17 21.4 21.4");
        SYMBOLS.put("Pickaxe", "S2.6 3.4 20.6 15.6 8.4;M7 3.4 C14.5 0.6 23.4 9.5 20.6 17 C19.2 12 12 4.8 7 3.4 Z");
        SYMBOLS.put("Target", "O12 12 8.6;-O12 12 6.3;R4 S1.9 12 1.2 12 7;O12 12 1.6");
        SYMBOLS.put("Trophy", "M6 1.8 L18 1.8 L18 8 C18 12.5 15.5 15 13.2 15.6 L13.2 18.6 L17 20 L17 22.5 L7 22.5 L7 20 L10.8 18.6 L10.8 15.6 C8.5 15 6 12.5 6 8 Z;X S1.6 6 4 2 4 2.3 8 6.8 10.8");
        SYMBOLS.put("Wings", "X M11.2 8 C8.4 3.4 4.4 2.6 0.8 3.4 C1.2 6 2 7.6 3.6 8.8 C3 9.1 2.5 9.2 2 9.2 C2.9 11.6 4.3 13 6.2 13.8 C5.6 14.1 5.2 14.2 4.8 14.2 C6.4 17 8.8 18.4 11.2 18.4 Z");
        SYMBOLS.put("Sun", "O12 12 5;R8 M10.2 5.6 L12 0.9 L13.8 5.6 Z");
        SYMBOLS.put("Flower", "R6 O12 5.4 3.9;O12 12 6;-O12 12 3.4;O12 12 2");
        SYMBOLS.put("Clover", "R4 M12 12 C5.6 8.6 6 1.2 9.6 1.2 C11 1.2 12 2.2 12 3.2 C12 2.2 13 1.2 14.4 1.2 C18 1.2 18.4 8.6 12 12 Z");
        SYMBOLS.put("Paw", "M12 11 C15.5 11 19 15.5 19 18.5 C19 21 17 22.2 15 22.2 C13.8 22.2 13 21.4 12 21.4 C11 21.4 10.2 22.2 9 22.2 C7 22.2 5 21 5 18.5 C5 15.5 8.5 11 12 11 Z;X O3.9 10.8 2.5;X O8.9 5 2.7");
        SYMBOLS.put("Ghost", "M12 1.4 C6.5 1.4 4 6 4 11 L4 22.6 L6.7 20 L9.3 22.6 L12 20 L14.7 22.6 L17.3 20 L20 22.6 L20 11 C20 6 17.5 1.4 12 1.4 Z;-X O8.9 10 1.9");
        SYMBOLS.put("Eye", "M1 12 C5 4.4 19 4.4 23 12 C19 19.6 5 19.6 1 12 Z;-O12 12 4.3;O12 12 2.4");
        SYMBOLS.put("Smile", "O12 12 11;-X O8 9 1.8;-S1.9 6.5 14.4 9 17.2 12 18.2 15 17.2 17.5 14.4");
        SYMBOLS.put("Music", "O5.6 18.8 3.6;O17.9 16.6 3.6;M7 18.8 L7 5 L21.5 1.8 L21.5 16.6 L19 16.6 L19 8 L9.5 10.1 L9.5 18.8 Z");
        SYMBOLS.put("Anchor", "O12 4 3;-O12 4 1.2;S2.3 12 7.4 12 21;S2.1 7.4 9.8 16.6 9.8;S2.3 2.8 14 4.2 17.8 7.8 20.5 12 21.5 16.2 20.5 19.8 17.8 21.2 14");
        SYMBOLS.put("Spade", "M12 1 C14 6 22 9.5 22 14.6 C22 19 16 20 13 16.8 L15.6 23 L8.4 23 L11 16.8 C8 20 2 19 2 14.6 C2 9.5 10 6 12 1 Z");
        SYMBOLS.put("Club", "O12 6.3 4.9;X O6.2 14 4.9;M10.6 9 L13.4 9 L13 16 L15.8 23 L8.2 23 L11 16 Z");
        SYMBOLS.put("Arrow", "M12 1 L21.4 11 L15 11 L15 23 L9 23 L9 11 L2.6 11 Z");
        SYMBOLS.put("Plus", "M9 2 L15 2 L15 9 L22 9 L22 15 L15 15 L15 22 L9 22 L9 15 L2 15 L2 9 L9 9 Z");
        SYMBOLS.put("Circle", "O12 12 11");
        SYMBOLS.put("Ring", "O12 12 11;-O12 12 7.4");
        SYMBOLS.put("Square", "M1.5 1.5 L22.5 1.5 L22.5 22.5 L1.5 22.5 Z");
        SYMBOLS.put("Triangle", "M12 1.8 L23.4 21.8 L0.6 21.8 Z");
        SYMBOLS.put("Line", "M0.5 10.6 L23.5 10.6 L23.5 13.4 L0.5 13.4 Z");
    }

    static List<String> symbols() { return List.copyOf(SYMBOLS.keySet()); }

    /** Letters as lines between points on a grid 4 wide and 6 high: "0602" goes from (0, 6) to (0, 2). */
    private static final Map<Character, String> LETTERS = new java.util.HashMap<>();
    static {
        String[] l = {"A0602204246 0444", "B003041423303 334445360600", "C4130100105163645", "D00304145360600", "E40000646 0333", "F400006 0333", "G41301001051636454323", "H0006 4046 0343", "I1030 2026 1636",
                "J4045361605", "K0006 400346", "L000646", "M0600234046", "N06004640", "O103041453616050110", "P06003041423303", "Q103041453616050110 2446", "R06003041423303 2346", "S413010010213334445361605", "T0040 2026",
                "U000516364540", "V002640", "W0016233640", "X0046 4006", "Y002340 2326", "Z00400646", "0103041453616050110 1432", "1112026 1636", "201103041420646", "30110304142334445361605 1333", "436300444", "54000023243453606",
                "630100105163645443303", "7004016", "8103041423344453616050413020110 1333", "916364541301001021343", "-1333", "!2024 2626", "?0110304142232324 2626", ".2626", "+0343 2125", "#1016 3036 0242 0444", "'2021", "_0646", ":2222 2525", "/4006"};
        for (String x : l) LETTERS.put(x.charAt(0), x.substring(1));
    }

    /** The characters that can be written on a cape. */
    static boolean canWrite(char c) { return c == ' ' || LETTERS.containsKey(Character.toUpperCase(c)); }

    private static final Map<String, Mask> MADE = new ConcurrentHashMap<>();

    static Mask symbol(String name) {
        String s = SYMBOLS.get(name);
        return s == null ? null : MADE.computeIfAbsent(name, k -> {
            Bits b = new Bits(24, 24, 128, 128);
            for (String part : s.split(";")) if (!part.isBlank()) b.part(part.trim());
            return b.mask();
        });
    }

    /** Words in capitals, side by side or under each other. Null when there's nothing to write. */
    static Mask text(String text, boolean down) {
        StringBuilder t = new StringBuilder();
        for (char ch : text.toUpperCase(java.util.Locale.ROOT).toCharArray()) if (canWrite(ch)) t.append(ch);
        String s = t.toString().strip();
        if (s.isEmpty()) return null;
        if (MADE.size() > 300) MADE.clear();   // a new one for each letter you type
        return MADE.computeIfAbsent((down ? "|" : "=") + s, k -> {
            int n = s.length();
            float step = down ? 7.8f : 5.7f, bw = down ? 5.4f : 5.4f + step * (n - 1), bh = down ? 7.4f + step * (n - 1) : 7.4f;
            float dots = Math.min(12, 900 / Math.max(bw, bh));
            Bits b = new Bits(bw, bh, Math.round(bw * dots), Math.round(bh * dots));
            for (int i = 0; i < n; i++) {
                String lines = LETTERS.get(s.charAt(i));
                if (lines == null) continue;
                float ox = 0.7f + (down ? 0 : i * step), oy = 0.7f + (down ? i * step : 0);
                for (String line : lines.split(" ")) {
                    float[] p = new float[line.length() / 2 * 2];
                    for (int j = 0; j < p.length; j += 2) { p[j] = ox + line.charAt(j) - '0'; p[j + 1] = oy + line.charAt(j + 1) - '0'; }
                    b.line(1.25f, p, false);
                }
            }
            return b.mask();
        });
    }

    /** A picture of yes and no, twice as fine as the mask it becomes. */
    private static final class Bits {
        private final int w, h, mw, mh;
        private final float bw, bh;
        private final boolean[] on;

        Bits(float bw, float bh, int mw, int mh) {
            this.bw = bw;
            this.bh = bh;
            this.mw = mw;
            this.mh = mh;
            w = mw * 2;
            h = mh * 2;
            on = new boolean[w * h];
        }

        Mask mask() {
            byte[] a = new byte[mw * mh];
            for (int y = 0; y < mh; y++) for (int x = 0; x < mw; x++) {
                int n = 0;
                for (int i = 0; i < 4; i++) if (on[(y * 2 + i / 2) * w + x * 2 + i % 2]) n++;
                a[y * mw + x] = (byte) (n * 255 / 4);
            }
            return new Mask(mw, mh, bw / bh, a);
        }

        void part(String p) {
            boolean cut = p.startsWith("-");
            if (cut) p = p.substring(1);
            boolean mirror = p.startsWith("X");
            if (mirror) p = p.substring(1).trim();
            int times = 1;
            if (p.startsWith("R")) { times = p.charAt(1) - '0'; p = p.substring(2).trim(); }
            for (float[] shape : shapes(p)) for (int i = 0; i < times; i++) {
                float[] q = turned(shape, i * 2 * Math.PI / times);
                fill(q, !cut);
                if (mirror) { for (int j = 0; j < q.length; j += 2) q[j] = 24 - q[j]; fill(q, !cut); }
            }
        }

        private static float[] turned(float[] p, double by) {
            float[] q = p.clone();
            if (by == 0) return q;
            float cos = (float) Math.cos(by), sin = (float) Math.sin(by);
            for (int i = 0; i < p.length; i += 2) {
                q[i] = 12 + (p[i] - 12) * cos - (p[i + 1] - 12) * sin;
                q[i + 1] = 12 + (p[i] - 12) * sin + (p[i + 1] - 12) * cos;
            }
            return q;
        }

        private static float[] numbers(String s) {
            String[] t = s.trim().split("\\s+");
            float[] n = new float[t.length];
            for (int i = 0; i < n.length; i++) n[i] = Float.parseFloat(t[i]);
            return n;
        }

        private static List<float[]> shapes(String p) {
            float[] n = numbers(p.charAt(0) == 'M' ? "0" : p.substring(1));
            if (p.charAt(0) == 'O') return List.of(circle(n[0], n[1], n[2]));
            if (p.charAt(0) == 'S') return round(n[0], java.util.Arrays.copyOfRange(n, 1, n.length));
            List<Float> out = new ArrayList<>();
            float x = 0, y = 0;
            for (String s : p.replace("Z", "").trim().split("(?=[MLC])")) {
                float[] v = numbers(s.substring(1));
                if (s.charAt(0) == 'C') {
                    for (int i = 1; i <= 14; i++) {
                        float t = i / 14f, u = 1 - t;
                        out.add(u * u * u * x + 3 * u * u * t * v[0] + 3 * u * t * t * v[2] + t * t * t * v[4]);
                        out.add(u * u * u * y + 3 * u * u * t * v[1] + 3 * u * t * t * v[3] + t * t * t * v[5]);
                    }
                    x = v[4];
                    y = v[5];
                } else { out.add(x = v[0]); out.add(y = v[1]); }
            }
            float[] a = new float[out.size()];
            for (int i = 0; i < a.length; i++) a[i] = out.get(i);
            return List.of(a);
        }

        private static float[] circle(float cx, float cy, float r) {
            float[] p = new float[72];
            for (int i = 0; i < 36; i++) { p[i * 2] = cx + r * (float) Math.cos(i * Math.PI / 18); p[i * 2 + 1] = cy + r * (float) Math.sin(i * Math.PI / 18); }
            return p;
        }

        /** A line with round ends and corners, as a circle on each point and a box between them. */
        private static List<float[]> round(float width, float[] p) {
            List<float[]> out = new ArrayList<>();
            float r = width / 2;
            for (int i = 0; i < p.length; i += 2) {
                out.add(circle(p[i], p[i + 1], r));
                if (i == 0) continue;
                float dx = p[i] - p[i - 2], dy = p[i + 1] - p[i - 1], len = (float) Math.hypot(dx, dy);
                if (len == 0) continue;
                float nx = -dy / len * r, ny = dx / len * r;
                out.add(new float[]{p[i - 2] + nx, p[i - 1] + ny, p[i] + nx, p[i + 1] + ny, p[i] - nx, p[i + 1] - ny, p[i - 2] - nx, p[i - 1] - ny});
            }
            return out;
        }

        void line(float width, float[] p, boolean cut) { for (float[] s : round(width, p)) fill(s, !cut); }

        /** Fills an outline, row by row. */
        private void fill(float[] p, boolean value) {
            int n = p.length / 2;
            float[] cross = new float[n];
            for (int row = 0; row < h; row++) {
                float y = (row + 0.5f) * bh / h;
                int k = 0;
                for (int i = 0, j = n - 1; i < n; j = i++) {
                    float y1 = p[j * 2 + 1], y2 = p[i * 2 + 1];
                    if (y1 <= y != y2 <= y) cross[k++] = p[j * 2] + (y - y1) / (y2 - y1) * (p[i * 2] - p[j * 2]);
                }
                java.util.Arrays.sort(cross, 0, k);
                for (int i = 0; i + 1 < k; i += 2)
                    for (int x = Math.max(0, Math.round(cross[i] * w / bw)), end = Math.min(w, Math.round(cross[i + 1] * w / bw)); x < end; x++) on[row * w + x] = value;
            }
        }
    }
}
