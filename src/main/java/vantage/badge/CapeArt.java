package vantage.badge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import vantage.remote.Live;

import java.util.ArrayList;
import java.util.List;

/** Paints a cape from what the owner picked, with smooth edges (1.3.15-beta.10). Only sums, so it can run on any thread. */
public final class CapeArt {
    private CapeArt() {}

    /** How many dots of the picture one pixel of the game's cape has. */
    public static final int S = 16;
    /** The same for a cape that moves: it's many pictures, so each is a little smaller. */
    public static final int S_MOVING = 12;
    /** The size of a drawing made by hand, and how many colours it can have. */
    public static final int ART_W = 20, ART_H = 32, ART_COLORS = 24;
    /** The most symbols and words on one cape. */
    public static final int MOST = 8;

    /** A symbol or some words on the cape. x, y: its middle, on a cape 10 wide and 16 high. size: its height. */
    public record Sticker(String symbol, String text, boolean down, int color, float x, float y, float size, int turn, String many, boolean outline, int outlineColor,
                          float strength, boolean flip, String move) {
        static Sticker of(JsonObject o) {
            boolean words = Live.str(o, "k").equals("text");
            return new Sticker(words ? "" : Live.str(o, "v"), words ? Live.str(o, "v") : "", Live.bool(o, "down"), CapeArt.color(o, "col", 0xFFFFFF),
                    number(o, "x", 50, 0, 100) / 10f, number(o, "y", 80, 0, 160) / 10f, number(o, "s", 60, 5, 200) / 10f, (int) number(o, "r", 0, 0, 360), Live.str(o, "many"), Live.bool(o, "line"), CapeArt.color(o, "lc", 0x000000),
                    number(o, "see", 100, 0, 100) / 100f, Live.bool(o, "flip"), moves(Live.str(o, "mv"), MARK_MOVES));
        }

        CapeMarks.Mask mask() { return text.isEmpty() ? CapeMarks.symbol(symbol) : CapeMarks.text(text, down); }

        /** Its height as it's drawn: words are kept small enough to fit on the cape. */
        public float height() {
            CapeMarks.Mask m = mask();
            if (m == null) return size;
            boolean side = Math.abs(Math.sin(Math.toRadians(turn))) > 0.7;
            return text.isEmpty() ? size : Math.min(size, Math.min((side ? 14.6f : 8.8f) / m.ratio(), side ? 8.8f : 14.6f));
        }

        public float width() { CapeMarks.Mask m = mask(); return m == null ? size : height() * m.ratio(); }

        /** Whether this place on the cape is on it (or nearly). */
        public boolean over(float px, float py) {
            double r = Math.toRadians(-turn), dx = px - x, dy = py - y;
            return Math.abs(dx * Math.cos(r) - dy * Math.sin(r)) <= Math.max(1, width() / 2) && Math.abs(dx * Math.sin(r) + dy * Math.cos(r)) <= Math.max(1, height() / 2);
        }
    }

    /** What a symbol, a picture or the pattern can do on a cape that moves. The first of each is nothing. */
    public static final String[] MARK_MOVES = {"Still", "Bob", "Spin", "Beat", "Swing"}, PHOTO_MOVES = {"Still", "Scroll", "Zoom", "Swing"}, PATTERN_MOVES = {"Still", "Flow", "Swap", "Rainbow"};

    private static String moves(String s, String[] known) { return List.of(known).indexOf(s) > 0 ? s : ""; }

    /**
     * A picture on the cape (1.3.16). x, y: its middle. size: 1 just covers the cape. frames: how many are under each other in the picture.
     * file: it's a cape file for the game, so every part goes where that file has it. cut: how much is taken out as background, 0 for nothing.
     */
    public record Photo(String id, int frames, float x, float y, float size, int turn, boolean flip, boolean repeat, boolean crisp, boolean file,
                        String tone, float light, float vivid, float strength, int cut, String move) {
        static Photo of(JsonObject c) {
            if (!(c.get("photo") instanceof JsonObject o) || Live.str(o, "id").isEmpty()) return null;
            return new Photo(Live.str(o, "id"), (int) number(o, "n", 1, 1, 24), number(o, "x", 50, -300, 400) / 10f, number(o, "y", 80, -400, 560) / 10f, number(o, "s", 100, 5, 800) / 100f,
                    (int) number(o, "r", 0, 0, 360), Live.bool(o, "flip"), Live.bool(o, "many"), Live.bool(o, "crisp"), Live.bool(o, "file"), Live.str(o, "tone"),
                    number(o, "light", 100, 0, 200) / 100f, number(o, "vivid", 100, 0, 200) / 100f, number(o, "see", 100, 0, 100) / 100f, (int) number(o, "cut", 0, 0, 100), moves(Live.str(o, "mv"), PHOTO_MOVES));
        }

        /** How wide it is for its height. */
        public float ratio() { CapePictures.Pic p = CapePictures.get(id); return p == null ? 1 : p.w() / (p.h() / (float) frames); }

        /** Its height on the cape. */
        public float height() { return Math.max(16, 10 / ratio()) * size; }

        public float width() { return height() * ratio(); }
    }

    /** What moves, all together in rounds of so many milliseconds. */
    record Anim(String pattern, boolean shine, boolean sparkles, boolean edge, int ms) {
        static Anim of(JsonObject c) {
            JsonObject o = c.get("anim") instanceof JsonObject a ? a : new JsonObject();
            return new Anim(moves(Live.str(o, "p"), PATTERN_MOVES), Live.bool(o, "shine"), Live.bool(o, "spark"), Live.bool(o, "edge"), (int) number(o, "sec", 40, 5, 200) * 100);
        }
    }

    /** Everything the owner can pick. Capes from before 1.3.15-beta.10 have a word instead of a number for most of it, and one symbol. */
    record Look(int a, int b, int third, String style, float size, int turn, float strength, List<Sticker> stickers, String art, String palette,
                String edge, float edgeWidth, int edgeColor, float folds, float dark, float cloth, float shine, boolean sameWings, boolean plainInside, Photo photo, Anim anim) {
        static Look of(JsonObject c) {
            List<Sticker> on = new ArrayList<>();
            if (c.get("layers") instanceof JsonArray l) { for (JsonElement e : l) if (on.size() < MOST && e instanceof JsonObject o) on.add(Sticker.of(o)); }
            else if (CapeMarks.symbol(Live.str(c, "mark")) != null) on.add(Sticker.of(oldMark(c)));
            boolean shade = Live.bool(c, "shade");
            String word = Live.str(c, "edge");
            float width = number(c, "ew", word.equals("Thin") ? 5 : word.equals("Thick") ? 10 : 0, 0, 40) / 10f;
            return new Look(color(c, "a", 0x22C3E6), color(c, "b", 0x0F1620), color(c, "c", 0xFFFFFF), Live.str(c, "style"),
                    number(c, "ps", switch (Live.str(c, "size")) { case "Small" -> 50; case "Big" -> 200; default -> 100; }, 25, 400) / 100f,
                    (int) number(c, "pt", Live.bool(c, "flip") ? 180 : 0, 0, 360), number(c, "soft", 100, 0, 100) / 100f, List.copyOf(on), Live.str(c, "art"), Live.str(c, "pal"),
                    Live.str(c, "es"), width, color(c, "ec", 0xFFFFFF), number(c, "folds", shade ? 50 : 0, 0, 100) / 100f, number(c, "dark", shade ? 55 : 0, 0, 100) / 100f,
                    number(c, "cloth", 0, 0, 100) / 100f, number(c, "shine", 0, 0, 100) / 100f, Live.str(c, "wings").equals("Same"), Live.str(c, "inside").equals("Plain"), Photo.of(c), Anim.of(c));
        }

        Look wordless() {
            return new Look(a, b, third, style, size, turn, strength, stickers.stream().filter(s -> s.text.isEmpty()).toList(), art, palette, edge, edgeWidth, edgeColor, folds, dark, cloth, shine, sameWings, plainInside, photo, anim);
        }

        /** Whether anything on it moves. */
        boolean moves() {
            return !anim.pattern.isEmpty() && (!anim.pattern.equals("Flow") || FLOWS.contains(style)) || anim.shine || anim.sparkles || anim.edge
                    || photo != null && (photo.frames > 1 || !photo.move.isEmpty()) || stickers.stream().anyMatch(s -> !s.move.isEmpty());
        }

        /** How many pictures one round needs: enough to look smooth, few enough to keep. */
        int frames() { return moves() ? Math.max(photo == null ? 12 : Math.max(12, photo.frames), Math.min(30, anim.ms * 12 / 1000)) : 1; }

        /** Whether its picture is here, if it has one. */
        boolean ready() { return photo == null || CapePictures.get(photo.id) != null; }
    }

    static int color(JsonObject o, String k, int def) { return 0xFF000000 | Live.color(o, k, def); }

    /** A number, kept between two others; def when there's none. */
    static float number(JsonObject o, String k, int def, int least, int most) { return o.has(k) ? Math.max(least, Math.min(most, Live.num(o, k))) : def; }

    /** The one symbol of an older cape, the way it's kept now. */
    private static JsonObject oldMark(JsonObject c) {
        int size = switch (Live.str(c, "msize")) { case "Small" -> 40; case "Big" -> 80; default -> 60; };
        JsonObject o = new JsonObject();
        o.addProperty("k", "symbol");
        o.addProperty("v", Live.str(c, "mark"));
        o.addProperty("col", Live.str(c, "mc").isEmpty() ? "#FFFFFF" : Live.str(c, "mc"));
        o.addProperty("x", 50);
        o.addProperty("y", switch (Live.str(c, "spot")) { case "Top" -> 15 + size / 2; case "Bottom" -> 145 - size / 2; default -> 80; });
        o.addProperty("s", size);
        return o;
    }

    /** Changes a cape made before 1.3.15-beta.10 to how they're kept now; it looks the same. */
    public static void modern(JsonObject c) {
        if (!c.has("layers")) {
            JsonArray l = new JsonArray();
            if (CapeMarks.symbol(Live.str(c, "mark")) != null) l.add(oldMark(c));
            c.add("layers", l);
        }
        Look k = Look.of(c);
        c.addProperty("ps", Math.round(k.size * 100));
        c.addProperty("pt", k.turn);
        c.addProperty("ew", Math.round(k.edgeWidth * 10));
        c.addProperty("folds", Math.round(k.folds * 100));
        c.addProperty("dark", Math.round(k.dark * 100));
        if (!c.has("wings")) c.addProperty("wings", "Fade");
    }

    /** Also keeps the nearest thing older versions of Vantage can draw, for players who haven't updated. */
    public static void forOlder(JsonObject c) {
        Look k = Look.of(c);
        c.addProperty("size", k.size < 0.75f ? "Small" : k.size > 1.5f ? "Big" : "Normal");
        c.addProperty("flip", k.turn > 135 && k.turn < 225);
        c.addProperty("shade", k.folds + k.dark > 0.3f);
        c.addProperty("edge", k.edgeWidth <= 0 ? "None" : k.edgeWidth <= 0.7f ? "Thin" : "Thick");
        c.addProperty("mark", "None");
        for (Sticker s : k.stickers) if (s.text.isEmpty()) {
            c.addProperty("mark", s.symbol);
            c.addProperty("mc", vantage.ui.Widgets.hex(s.color));
            c.addProperty("spot", s.y < 6 ? "Top" : s.y > 10 ? "Bottom" : "Middle");
            c.addProperty("msize", s.size < 5 ? "Small" : s.size > 7 ? "Big" : "Normal");
            break;
        }
    }

    // ------------------------------------------------------------------ a drawing made by hand

    /** The drawing in a cape: a colour for each square, 0 where nothing is drawn. */
    public static int[] art(JsonObject c) { return art(Live.str(c, "art"), Live.str(c, "pal")); }

    private static int[] art(String art, String pal) {
        int[] px = new int[ART_W * ART_H];
        if (art.isEmpty() || pal.isEmpty()) return px;
        String[] p = pal.split(",");
        int[] col = new int[p.length];
        for (int i = 0; i < p.length; i++) try { col[i] = 0xFF000000 | Integer.parseInt(p[i].trim(), 16); } catch (NumberFormatException e) { col[i] = 0; }
        for (int i = 0; i < Math.min(px.length, art.length()); i++) { int n = art.charAt(i) - 'a'; if (n >= 0 && n < col.length) px[i] = col[n]; }
        return px;
    }

    /** Keeps a drawing in a cape. A colour too many becomes the nearest one it already has. */
    public static void art(JsonObject c, int[] px) {
        List<Integer> pal = new ArrayList<>();
        StringBuilder s = new StringBuilder();
        for (int v : px) {
            if (v == 0) { s.append('.'); continue; }
            int rgb = v & 0xFFFFFF, at = pal.indexOf(rgb);
            if (at < 0 && pal.size() < ART_COLORS) { at = pal.size(); pal.add(rgb); }
            else if (at < 0) { at = 0; for (int i = 1; i < pal.size(); i++) if (far(pal.get(i), rgb) < far(pal.get(at), rgb)) at = i; }
            s.append((char) ('a' + at));
        }
        c.remove("art");
        c.remove("pal");
        if (pal.isEmpty()) return;
        c.addProperty("art", s.toString());
        c.addProperty("pal", String.join(",", pal.stream().map(v -> String.format("%06X", v)).toList()));
    }

    private static int far(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return 2 * r * r + 4 * g * g + 3 * l * l;
    }

    // ------------------------------------------------------------------ painting

    /** What a sticker needs for each dot, worked out once. */
    private record Placed(Sticker s, CapeMarks.Mask m, float x, float y, float w, float h, float cos, float sin) {}

    /** Works out the colour at any place of one cape. */
    private static final class Brush {
        final Look k;
        final List<Placed> placed = new ArrayList<>();
        final int[] art;
        final float cos, sin, wide, high;
        final int a, b, third, edgeColor;
        final float t, flow;   // how far through its round the cape is, 0 to 1
        final Print print;

        Brush(Look k, float t) {
            this.k = k;
            this.t = t;
            flow = k.anim.pattern.equals("Flow") ? t : 0;
            float wave = (float) Math.sin(t * 2 * Math.PI);
            for (Sticker s : k.stickers) {
                CapeMarks.Mask m = s.mask();
                double r = Math.toRadians(-s.turn - (s.move.equals("Spin") ? 360 * t : s.move.equals("Swing") ? 14 * wave : 0));
                float big = s.move.equals("Beat") ? 1 + 0.16f * (float) Math.pow(Math.max(0, Math.sin(t * 4 * Math.PI)), 2) : 1;
                if (m != null) placed.add(new Placed(s, m, s.x, s.y + (s.move.equals("Bob") ? 0.7f * wave : 0), s.width() * big, s.height() * big, (float) Math.cos(r), (float) Math.sin(r)));
            }
            print = k.photo == null ? null : Print.of(k, t);
            art = k.art.isEmpty() ? null : art(k.art, k.palette);
            double r = Math.toRadians(-k.turn);
            cos = k.turn == 0 ? 1 : (float) Math.cos(r);
            sin = k.turn == 0 ? 0 : (float) Math.sin(r);
            wide = Math.abs(cos) * 5 + Math.abs(sin) * 8;
            high = Math.abs(cos) * 8 + Math.abs(sin) * 5;
            int one = k.a, two = k.b, three = k.third, line = k.edgeColor;
            if (k.anim.pattern.equals("Swap")) { float s = 0.5f - 0.5f * (float) Math.cos(t * 2 * Math.PI); one = mix(k.a, k.b, s); two = mix(k.b, k.a, s); }
            if (k.anim.pattern.equals("Rainbow")) { one = hue(one, t); two = hue(two, t); three = hue(three, t); line = hue(line, t); }
            a = one;
            b = k.strength >= 1 ? two : mix(one, two, k.strength);
            third = k.strength >= 1 ? three : mix(one, three, k.strength);
            edgeColor = line;
        }

        int at(float x, float y) {
            if (art != null) {
                int c = art[Math.min(ART_H - 1, (int) (y * ART_H / 16)) * ART_W + Math.min(ART_W - 1, (int) (x * ART_W / 10))];
                if (c != 0) return c;
            }
            float edge = k.edgeWidth <= 0 ? 0 : edge(x, y);
            float dx = x - 5, dy = y - 8, px = dx * cos - dy * sin, py = dx * sin + dy * cos;
            int col = pattern(px + 5, py + 8, clamp(px / (2 * wide) + 0.5f), clamp(py / (2 * high) + 0.5f), a, b, third, k.size, k.style, flow);
            if (print != null) col = print.over(x, y, col);
            for (Placed p : placed) if (p.s.many.equals("All over")) col = stick(p, x, y, col);   // these go on under the edge
            if (edge > 0) col = mix(col, edgeColor, edge);
            for (Placed p : placed) if (!p.s.many.equals("All over")) col = stick(p, x, y, col);
            return col;
        }

        /** How much of the edge is here, 0 to 1. */
        private float edge(float x, float y) {
            float side = Math.min(x, 10 - x), top = Math.min(y, 16 - y), in = Math.min(side, top), w = k.edgeWidth, along = side < top ? y : x;
            return switch (k.edge) {
                case "Double" -> in < w * 0.45f || in > w * 0.8f && in < w * 1.15f ? 1 : 0;
                case "Dashes" -> Math.max(side, top) < w || in < w && frac((along - (side < top ? 8 : 5)) / 2 + 0.25f) < 0.5f ? 1 : 0;
                case "Stitches" -> Math.abs(in - w) < 0.14f && Math.max(side, top) > w - 0.14f && frac((along - (side < top ? 8 : 5)) + 0.3f) < 0.6f ? 1 : 0;
                case "Glow" -> { float t = clamp(1 - in / (w * 2.5f)); yield t * t; }
                default -> in < w ? 1 : 0;
            };
        }

        private static int stick(Placed p, float x, float y, int col) {
            Sticker s = p.s;
            if (s.many.equals("All over")) {
                float gapX = p.w * 1.3f, gapY = p.h * 1.3f, v = (y - p.y) / gapY;
                int row = Math.round(v);
                float u = (x - p.x) / gapX - ((row & 1) == 1 ? 0.5f : 0);
                return stamp(p, (u - Math.round(u)) * gapX, (v - row) * gapY, col);
            }
            col = stamp(p, x - p.x, y - p.y, col);
            return s.many.equals("Pair") ? stamp(p, 10 - x - p.x, y - p.y, col) : col;
        }

        private static int stamp(Placed p, float dx, float dy, int col) {
            float line = p.s.outline ? 0.32f : 0;
            float lx = dx * p.cos - dy * p.sin, ly = dx * p.sin + dy * p.cos;
            if (p.s.flip) lx = -lx;
            if (Math.abs(lx) > p.w / 2 + line || Math.abs(ly) > p.h / 2 + line) return col;
            float u = lx / p.w + 0.5f, v = ly / p.h + 0.5f, in = p.m.at(u, v);
            if (line > 0 && in < 1) {
                float near = in;
                for (int i = 0; i < 12 && near < 1; i++) near = Math.max(near, p.m.at(u + ROUND[i * 2] * line / p.w, v + ROUND[i * 2 + 1] * line / p.h));
                if (near > 0) col = mix(col, p.s.outlineColor, near * p.s.strength);
            }
            return in > 0 ? mix(col, p.s.color, in * p.s.strength) : col;
        }
    }

    private static final float[] ROUND = new float[24];
    static { for (int i = 0; i < 12; i++) { ROUND[i * 2] = (float) Math.cos(i * Math.PI / 6); ROUND[i * 2 + 1] = (float) Math.sin(i * Math.PI / 6); } }

    /** The back of a cape, w x h dots. Where colours meet, a dot is the average of 16 places in it. */
    static int[] face(Look k, int w, int h) { return face(new Brush(k, 0), w, h); }

    private static int[] face(Brush b, int w, int h) {
        Look k = b.k;
        Glint glint = Glint.of(b);
        float sx = 10f / w, sy = 16f / h;
        int[] one = new int[w * h], px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) one[y * w + x] = b.at((x + 0.5f) * sx, (y + 0.5f) * sy);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = y * w + x, c = one[i];
            boolean meets = x > 0 && differs(c, one[i - 1]) || x < w - 1 && differs(c, one[i + 1]) || y > 0 && differs(c, one[i - w]) || y < h - 1 && differs(c, one[i + w]);
            if (meets) {
                int r = 0, g = 0, l = 0;
                for (int j = 0; j < 16; j++) {
                    int v = b.at((x + (j % 4 + 0.5f) / 4) * sx, (y + (j / 4 + 0.5f) / 4) * sy);
                    r += v >> 16 & 255;
                    g += v >> 8 & 255;
                    l += v & 255;
                }
                c = 0xFF000000 | (r + 8) / 16 << 16 | (g + 8) / 16 << 8 | (l + 8) / 16;
            }
            if (glint != null) c = glint.over(c, (x + 0.5f) * sx, (y + 0.5f) * sy);
            px[i] = k.folds + k.dark + k.cloth + k.shine > 0 ? cloth(k, c, x, y, (x + 0.5f) * sx, (y + 0.5f) * sy) : c;
        }
        return px;
    }

    private static boolean differs(int a, int b) {
        return a != b && (Math.abs((a >> 16 & 255) - (b >> 16 & 255)) > 8 || Math.abs((a >> 8 & 255) - (b >> 8 & 255)) > 8 || Math.abs((a & 255) - (b & 255)) > 8);
    }

    /** Folds, the darker bottom, threads and shine, on top of a finished colour. */
    private static int cloth(Look k, int c, int dx, int dy, float x, float y) {
        float light = 1;
        if (k.folds > 0) light += k.folds * (0.35f + 0.65f * y / 16) * (0.26f * (float) Math.sin(x * 1.9 + Math.sin(y * 0.3) * 0.7) - 0.1f);
        if (k.dark > 0) light *= 1 - k.dark * 0.65f * (y / 16) * (y / 16);
        if (k.cloth > 0) light += k.cloth * weave(x * 9.6f, y * 9.6f);
        c = light <= 1 ? mix(0xFF000000, c, Math.max(0, light)) : mix(c, 0xFFFFFFFF, Math.min(0.6f, (light - 1) * 0.8f));
        if (k.shine > 0) { float d = (x + y * 0.55f - 7.5f) / 1.7f; c = mix(c, 0xFFFFFFFF, k.shine * 0.45f * (float) Math.exp(-d * d)); }
        return c;
    }

    /** Threads going over and under each other, 9.6 to a pixel of the game's cape. */
    private static float weave(float x, float y) {
        float u = frac(x) - 0.5f, v = frac(y) - 0.5f, round = odd(x) == odd(y) ? 0.25f - u * u : 0.25f - v * v;
        return (round - 0.13f) * 0.5f + 0.05f * (noise(odd(x) == odd(y) ? (int) Math.floor(x) : (int) Math.floor(y), 5) - 0.5f);
    }

    /** What passes over a moving cape: the light band, sparkles and the light running along the edge. */
    private record Glint(Brush b, float band, float[] stars) {
        static Glint of(Brush b) {
            Anim m = b.k.anim;
            if (!m.shine && !m.sparkles && !m.edge) return null;
            float[] stars = new float[m.sparkles ? 22 * 3 : 0];
            for (int i = 0; i < stars.length; i += 3) {
                stars[i] = 0.4f + 9.2f * noise(i, 71);
                stars[i + 1] = 0.4f + 15.2f * noise(i, 72);
                stars[i + 2] = (float) Math.pow(Math.max(0, Math.sin((b.t + noise(i, 73)) * 2 * Math.PI)), 3) * (0.55f + 0.45f * noise(i, 74));
            }
            return new Glint(b, m.shine && b.t < 0.6f ? -3 + 25 * b.t / 0.6f : -99, stars);
        }

        int over(int c, float x, float y) {
            if (band > -50) { float d = (x + y * 0.55f - band) / 1.1f; c = mix(c, 0xFFFFFFFF, 0.6f * (float) Math.exp(-d * d)); }
            for (int i = 0; i < stars.length; i += 3) {
                float s = stars[i + 2], dx = Math.abs(x - stars[i]), dy = Math.abs(y - stars[i + 1]);
                if (s < 0.03f || dx > 0.9f || dy > 0.9f) continue;
                float ray = Math.max(0, 1 - (dx + dy) / (0.85f * s)) * (float) Math.exp(-Math.min(dx, dy) * 14) + (float) Math.exp(-(dx * dx + dy * dy) * 45);
                c = mix(c, 0xFFFFFFFF, Math.min(1, ray * s));
            }
            if (b.k.anim.edge) {
                float w = Math.max(0.55f, b.k.edgeWidth), in = Math.min(Math.min(x, 10 - x), Math.min(y, 16 - y));
                if (in < w * 1.6f) {
                    float way = in == y ? x : in == 10 - x ? 10 + y : in == 16 - y ? 26 + 10 - x : 36 + 16 - y;   // once around is 52
                    float behind = frac(b.t * 2 - way / 26);   // two lights, one on each side
                    float light = Math.max((float) Math.exp(-behind * 7), (float) Math.exp(-(1 - behind) * 40)) * clamp((w * 1.6f - in) / (w * 0.6f));
                    c = mix(c, b.k.edgeWidth > 0 ? 0xFFFFFFFF : mix(b.edgeColor, 0xFFFFFFFF, 0.35f), light * 0.95f);
                }
            }
            return c;
        }
    }

    /** The picture on a cape, ready to be asked for its colour at any place. */
    private record Print(Photo p, CapePictures.Ready img, int frame, float x, float y, float w, float h, float cos, float sin, float up, float turned, int one, int two, float detail) {
        static Print of(Look k, float t) {
            Photo p = k.photo;
            CapePictures.Ready img = CapePictures.ready(p.id, p.frames, p.cut);
            if (img == null) return null;
            float wave = (float) Math.sin(t * 2 * Math.PI), big = p.move.equals("Zoom") ? 1.08f + 0.08f * wave : 1;
            double r = Math.toRadians(-p.turn - (p.move.equals("Swing") ? 5 * wave : 0));
            float w = p.width() * big, h = p.height() * big;
            return new Print(p, img, Math.min(p.frames - 1, (int) (t * p.frames)), p.x, p.y, w, h, (float) Math.cos(r), (float) Math.sin(r), p.move.equals("Scroll") ? t : 0,
                    k.anim.pattern.equals("Rainbow") ? t : 0, k.a, k.b, (p.file ? 64 : w) * (k.moves() ? S_MOVING : S));
        }

        int over(float px, float py, int col) {
            float u, v;
            if (p.file) { u = (px + 1) / 64; v = (py + 1) / 32; }
            else {
                float dx = px - x, dy = py - y;
                u = (dx * cos - dy * sin) / w;
                v = (dx * sin + dy * cos) / h;
                if (p.flip) u = -u;
                u += 0.5f;
                v += 0.5f + up;
                boolean again = p.repeat || p.move.equals("Scroll");
                if (again) { u = p.repeat ? frac(u) : u; v = frac(v); }
                if (u < 0 || v < 0 || u >= 1 || v >= 1) return col;
            }
            return on(img.at(frame, u, v, detail, p.crisp, !p.file && (p.repeat || p.move.equals("Scroll"))), col);
        }

        /** Its colour, changed the way it's picked, on top of another. */
        int on(int c, int under) {
            int alpha = c >>> 24;
            if (alpha == 0) return under;
            float r = c >> 16 & 255, g = c >> 8 & 255, l = c & 255, grey = 0.3f * r + 0.59f * g + 0.11f * l;
            switch (p.tone) {
                case "Grey" -> r = g = l = grey;
                case "My colours" -> { int m = mix(two, one, grey / 255); r = m >> 16 & 255; g = m >> 8 & 255; l = m & 255; }
                case "Old" -> { r = Math.min(255, grey * 1.07f + 22); g = Math.min(255, grey * 0.95f + 8); l = grey * 0.74f; }
                case "Neon" -> { r = 255 * smooth(smooth(r / 255)); g = 255 * smooth(smooth(g / 255)); l = 255 * smooth(smooth(l / 255)); }
                default -> {}
            }
            if (p.vivid != 1) { r = grey + (r - grey) * p.vivid; g = grey + (g - grey) * p.vivid; l = grey + (l - grey) * p.vivid; }
            if (p.light < 1) { r *= p.light; g *= p.light; l *= p.light; }
            else if (p.light > 1) { float up = p.light - 1; r += (255 - r) * up; g += (255 - g) * up; l += (255 - l) * up; }
            int out = 0xFF000000 | byteOf(r) << 16 | byteOf(g) << 8 | byteOf(l);
            if (turned > 0) out = hue(out, turned);
            return mix(under, out, alpha / 255f * p.strength);
        }
    }

    private static int byteOf(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    /** The colour turned around the colour wheel, t of the way, as bright as it was. */
    private static int hue(int c, float t) {
        if (t == 0) return c;
        float cos = (float) Math.cos(t * 2 * Math.PI), sin = (float) Math.sin(t * 2 * Math.PI), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return 0xFF000000
                | byteOf(r * (0.299f + 0.701f * cos + 0.168f * sin) + g * (0.587f - 0.587f * cos + 0.330f * sin) + b * (0.114f - 0.114f * cos - 0.497f * sin)) << 16
                | byteOf(r * (0.299f - 0.299f * cos - 0.328f * sin) + g * (0.587f + 0.413f * cos + 0.035f * sin) + b * (0.114f - 0.114f * cos + 0.292f * sin)) << 8
                | byteOf(r * (0.299f - 0.300f * cos + 1.250f * sin) + g * (0.587f - 0.588f * cos - 1.050f * sin) + b * (0.114f + 0.886f * cos - 0.203f * sin));
    }

    /** The whole picture in the game's 64 x 32 cape layout, times {@link #S}: the back at 1, 1, the inside at 12, 1, and the two wings. */
    static int[] paint(Look k) { return paint(k, 0, S); }

    /** The same, t (0 to 1) of the way through its round, with s dots for each pixel of the game's cape. */
    static int[] paint(Look k, float t, int s) {
        Brush b = new Brush(k, t);
        int w = 64 * s;
        int[] px = new int[w * 32 * s], back = face(b, 10 * s, 16 * s);
        int side = k.edgeWidth > 0 && !k.edge.equals("Stitches") ? b.edgeColor : b.b;
        for (int y = 0; y < 22 * s; y++) for (int x = 0; x < 22 * s; x++) px[y * w + x] = side;
        for (int y = 0; y < 16 * s; y++) for (int x = 0; x < 10 * s; x++) {
            px[(y + s) * w + x + s] = back[y * 10 * s + x];
            px[(y + s) * w + x + 12 * s] = k.plainInside ? b.b : back[y * 10 * s + x];
        }
        for (int y = 0; y < 22 * s; y++) for (int x = 22 * s; x < 46 * s; x++) px[y * w + x] = mix(b.a, b.b, Math.min(1f, (float) y / s / 21f));
        boolean own = b.print != null && k.photo.file, wingsDone = false;
        if (own) {   // a cape file has its own sides, inside and maybe wings
            for (int y = 0; y < 17 * s; y++) for (int x = 0; x < 22 * s; x++) {
                float cx = (x + 0.5f) / s, cy = (y + 0.5f) / s;
                if (cy >= 1 && (cx >= 1 && cx < 11 || k.plainInside && cx >= 12)) continue;
                int c = b.print.img.at(b.print.frame, cx / 64, cy / 32, w, true, false);
                if (c >>> 24 > 127) px[y * w + x] = b.print.on(c, px[y * w + x]);
            }
            wingsDone = k.sameWings && b.print.img.wings();
        }
        if (k.sameWings && !wingsDone) {   // each wing is 10 x 20 on both sides
            int[] wing = face(new Brush(k.wordless(), t), 10 * s, 20 * s);   // the game mirrors one wing, and words with it
            for (int y = 0; y < 20 * s; y++) for (int x = 0; x < 10 * s; x++) px[(y + 2 * s) * w + x + 24 * s] = px[(y + 2 * s) * w + x + 36 * s] = wing[y * 10 * s + x];
        }
        for (int y = 0; y < 22 * s; y++) for (int x = 22 * s; x < 46 * s; x++) {
            float cx = (x + 0.5f) / s, cy = (y + 0.5f) / s;
            int i = y * w + x;
            if (wingsDone) { int c = b.print.img.at(b.print.frame, cx / 64, cy / 32, w, k.photo.crisp, false); px[i] = c >>> 24 > 127 ? b.print.on(c | 0xFF000000, px[i]) : px[i] & 0xFFFFFF; }
            else if (!wing(cx, cy)) px[i] &= 0xFFFFFF;   // see-through, but still its colour, so no dark line shows around it from far away
        }
        return px;
    }

    /** Where the game's own elytra begins and ends on each row from the third, so the wings have its shape and not a box's. */
    private static final int[] WING_FROM = {34, 34, 35, 35, 35, 35, 35, 35, 35, 36, 36, 36, 36, 36, 37, 37, 37, 38, 38, 39}, WING_TO = {42, 43, 44, 44, 44, 45, 45, 45, 45, 46, 46, 46, 46, 46, 46, 46, 46, 46, 46, 46};

    private static boolean wing(float x, float y) {
        if (y < 1) return x >= 31 && x < 40;
        if (y < 2) return x >= 32 && x < 34;
        if (x < 23) return y >= 11;
        float r = Math.max(0, Math.min(19, y - 2.5f)), t = r - (int) r;   // a smooth line from row to row
        int i = (int) r, j = Math.min(19, i + 1);
        return x >= WING_FROM[i] * (1 - t) + WING_FROM[j] * t && x < WING_TO[i] * (1 - t) + WING_TO[j] * t;
    }

    // ------------------------------------------------------------------ patterns

    /** Every pattern. Older versions of Vantage know the first 20 and draw a plain cape for the rest. */
    public static final String[] STYLES = {"Plain", "Fade", "Stripes", "Diagonal", "Checks", "Border", "Half", "Logo",
            "Columns", "Side fade", "Three bands", "Three fade", "Zigzag", "Waves", "Dots", "Diamonds", "Bricks", "Cross", "Rays", "Camo",
            "Glow", "Slash", "Hexagons", "Triangles", "Scales", "Plaid", "Argyle", "Stars", "Rings", "Spiral", "Sunburst", "Flames", "Drips", "Marble", "Galaxy", "Pixels"};
    /** The patterns that use the third colour. */
    public static final java.util.Set<String> THREE = java.util.Set.of("Three bands", "Three fade", "Camo", "Plaid", "Argyle", "Flames", "Marble", "Galaxy", "Pixels");
    /** The patterns that repeat, so their size can be changed. */
    public static final java.util.Set<String> SIZED = java.util.Set.of("Stripes", "Diagonal", "Checks", "Columns", "Zigzag", "Waves", "Dots", "Diamonds", "Bricks", "Camo",
            "Glow", "Hexagons", "Triangles", "Scales", "Plaid", "Argyle", "Stars", "Rings", "Spiral", "Flames", "Drips", "Marble", "Galaxy", "Pixels");

    /** The pattern's colour at x (0 to 10) and y (0 to 16); u and v are the same place as 0 to 1. size: 1 is normal. */
    static int pattern(float x, float y, float u, float v, int a, int b, int c, float size, String style) { return pattern(x, y, u, v, a, b, c, size, style, 0); }

    /** The patterns that can flow. */
    public static final java.util.Set<String> FLOWS = java.util.Set.of("Fade", "Stripes", "Diagonal", "Checks", "Half", "Columns", "Side fade", "Three bands", "Three fade", "Zigzag", "Waves", "Dots", "Diamonds", "Bricks", "Rays", "Camo",
            "Glow", "Slash", "Hexagons", "Triangles", "Scales", "Plaid", "Argyle", "Stars", "Rings", "Spiral", "Sunburst", "Flames", "Drips", "Marble", "Galaxy", "Pixels");

    /** The same, t (0 to 1) of the way through its round: at 1 it's back where it began. */
    private static int pattern(float x, float y, float u, float v, int a, int b, int c, float size, String style, float t) {
        float sx = x / size, sy = y / size, mx = (x - 5) / size, my = (y - 8) / size;
        float around = (float) (t * 2 * Math.PI), ox = t == 0 ? 0 : (float) Math.sin(around), oy = t == 0 ? 0 : 1 - (float) Math.cos(around);
        if (t > 0) {   // the ones that repeat downwards move on by one repeat
            sy -= t * switch (style) {
                case "Stripes", "Diagonal", "Triangles" -> 6;
                case "Checks", "Zigzag" -> 4;
                case "Waves", "Plaid" -> 5;
                case "Dots" -> 3.2f;
                case "Diamonds", "Bricks" -> 5.34f;
                case "Hexagons" -> 5.196f;
                case "Scales" -> 3;
                case "Argyle", "Stars" -> 6.4f;
                default -> 0;
            };
            if (style.equals("Columns")) sx -= t * 4;
        }
        return switch (style) {
            case "Fade" -> mix(a, b, t == 0 ? v : there(v / 2 - t));
            case "Stripes" -> odd(sy / 3) ? b : a;
            case "Diagonal" -> odd((sx + sy) / 3) ? b : a;
            case "Checks" -> odd(sx / 2) != odd(sy / 2) ? b : a;
            case "Border" -> u < 0.1f || v < 0.0625f || u > 0.9f || v > 0.9375f ? b : a;
            case "Half" -> frac(u - t) < 0.5f ? a : b;
            case "Logo" -> { CapeMarks.Mask m = CapeMarks.symbol("Vantage"); yield mix(a, b, m.at((x - 1) / 8, (y - 3) / 8)); }
            case "Columns" -> odd(sx / 2) ? b : a;
            case "Side fade" -> mix(a, b, t == 0 ? u : there(u / 2 - t));
            case "Three bands" -> { float w = t == 0 ? v : frac(v - t); yield w < 1 / 3f ? a : w < 2 / 3f ? b : c; }
            case "Three fade" -> t > 0 ? wheel(frac(v * 2 / 3 - t) * 3, a, b, c) : v < 0.5f ? mix(a, b, v * 2) : mix(b, c, v * 2 - 1);
            case "Zigzag" -> odd((sy + Math.abs(frac(sx / 5) - 0.5f) * 5) / 2) ? b : a;
            case "Waves" -> odd((sy + (float) Math.sin(sx * Math.PI / 2.5)) / 2.5f) ? b : a;
            case "Dots" -> { float p = frac(sx / 3.34f) - 0.5f, q = frac(sy / 3.2f) - 0.5f; yield p * p + q * q < 0.08f ? b : a; }
            case "Diamonds" -> Math.abs(frac(sx / 5) - 0.5f) + Math.abs(frac(sy / 5.34f) - 0.5f) < 0.36f ? b : a;
            case "Bricks" -> frac(sy / 2.67f) < 0.13f || frac(sx / 5 + (odd(sy / 2.67f) ? 0.5f : 0f)) < 0.07f ? b : a;
            case "Cross" -> Math.abs(x - 5) < 1 || Math.abs(y - 6) < 1 ? b : a;
            case "Rays" -> odd((float) (Math.atan2(y - 16, x - 5) / Math.PI * 9 + 20.5 - t * 2)) ? b : a;
            case "Camo" -> {
                double p = Math.sin(sx * 1.1 + ox * 0.6 + Math.sin(sy * 0.9 + oy * 0.4) * 1.6) + Math.sin(sy * 0.8 + oy * 0.6 + Math.sin(sx * 0.7 + 2 + ox * 0.4) * 1.8);
                yield p > 0.55 ? b : p < -0.65 ? c : a;
            }
            case "Glow" -> mix(b, a, smooth(Math.min(1, (float) Math.hypot(mx, my * 0.8f) / (6.5f * (1 + 0.22f * ox)))));
            case "Slash" -> t == 0 ? x * 1.6f + y < 16 ? a : b : frac((x * 1.6f + y) / 32 - t) < 0.5f ? a : b;
            case "Hexagons" -> hexEdge(sx / 3, sy / 3) < 0.07f ? b : a;
            case "Triangles" -> { float q = sy / 3, p = sx / 3.46f + (odd(q) ? 0.5f : 0), f = frac(p); yield Math.abs(f - 0.5f) * 2 < frac(q) ? b : a; }
            case "Scales" -> scales(sx / 2.5f, sy / 1.5f, a, b);
            case "Plaid" -> {
                float p = frac(sx / 5), q = frac(sy / 5);
                if (Math.abs(p - 0.75f) < 0.035f || Math.abs(q - 0.75f) < 0.035f) yield c;
                yield mix(a, b, (p < 0.5f ? 0.5f : 0) + (q < 0.5f ? 0.5f : 0));
            }
            case "Argyle" -> {
                float p = sx / 5, q = sy / 6.4f, d1 = p + q, d2 = p - q;
                if (Math.min(Math.abs(frac(d1) - 0.5f), Math.abs(frac(d2 + 0.0f) - 0.5f)) < 0.025f) yield c;
                yield odd(d1) != odd(d2) ? b : a;
            }
            case "Stars" -> {
                float q = sy / 3.2f, p = sx / 3.34f + (odd(q) ? 0.5f : 0);
                yield mix(a, b, CapeMarks.symbol("Star").at((frac(p) - 0.5f) * 1.5f + 0.5f, (frac(q) - 0.5f) * 1.45f + 0.5f));
            }
            case "Rings" -> odd((float) Math.hypot(mx, my) / 1.5f - t * 2) ? b : a;
            case "Spiral" -> odd((float) (Math.hypot(mx, my) / 2.2 + Math.atan2(my, mx) / Math.PI - t * 2)) ? b : a;
            case "Sunburst" -> odd((float) (Math.atan2(y - 8, x - 5) / Math.PI * 8 + 20.5 - t * 2)) ? b : a;
            case "Flames" -> {
                float from = 16 - y, high = flame(sx, 0, t) * 1.1f * size, low = flame(sx, 1.7f, t) * 0.6f * size;
                yield from < low ? c : from < high ? b : a;
            }
            case "Drips" -> {
                float p = sx / 1.43f;
                int n = (int) Math.floor(p);
                float f = Math.abs(frac(p) - 0.5f) * 2, end = (2 + 5.5f * noise(n, 3) + (t == 0 ? 0 : 1.1f * (float) (Math.sin(around + n * 2.4) - Math.sin(n * 2.4)))) * size, round = (float) Math.sqrt(Math.max(0, 1 - f * f)) * 0.7f * size;
                yield y < end + round && (f < 0.86f || y < 2.2f * size) ? b : a;
            }
            case "Marble" -> {
                float n = cloud(sx * 0.55f + ox * 0.35f, sy * 0.55f + oy * 0.35f), s = Math.abs((float) Math.sin((sx + sy * 0.6f) * 0.7f + n * 7));
                yield s < 0.09f ? c : mix(b, a, smooth(Math.min(1, s * 1.25f)));
            }
            case "Galaxy" -> {
                float n = cloud(sx * 0.4f + ox * 0.5f, sy * 0.4f + 9 + oy * 0.5f), p = sx * 1.7f, q = sy * 1.7f;
                int ix = (int) Math.floor(p), iy = (int) Math.floor(q);
                float star = noise(ix, iy * 31 + 7), dx = frac(p) - 0.3f - 0.4f * noise(ix, iy * 17 + 1), dy = frac(q) - 0.3f - 0.4f * noise(ix * 13, iy + 5);
                if (t > 0) star -= 0.16f * (1 - (float) Math.cos(around + ix * 1.7 + iy * 2.9)) / 2;
                if (star > 0.72f && dx * dx + dy * dy < (star - 0.7f) * 0.12f) yield c;
                yield mix(a, b, smooth(clamp((n - 0.3f) * 2.4f)));
            }
            case "Pixels" -> { float n = noise((int) Math.floor(sx), (int) Math.floor(sy)); if (t > 0) n = there(n / 2 + t); yield n < 0.45f ? a : n < 0.8f ? b : mix(b, c, 0.75f); }
            default -> a;
        };
    }

    /** Goes from 0 up to 1 and back down while v goes from 0 to 1. */
    private static float there(float v) { float f = frac(v) * 2; return f <= 1 ? f : 2 - f; }

    /** a at 0, b at 1, c at 2 and a again at 3. */
    private static int wheel(float v, int a, int b, int c) { return v < 1 ? mix(a, b, v) : v < 2 ? mix(b, c, v - 1) : mix(c, a, v - 2); }

    private static float hexEdge(float x, float y) {   // how far from the nearest line between six-sided cells
        float best = 9, next = 9;
        int row = Math.round(y / 0.866f);
        for (int r = row - 1; r <= row + 1; r++) {
            float off = (r & 1) == 0 ? 0 : 0.5f;
            int col = Math.round(x - off);
            for (int i = col - 1; i <= col + 1; i++) {
                float dx = x - i - off, dy = y - r * 0.866f, d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d < best) { next = best; best = d; } else if (d < next) next = d;
            }
        }
        return (next - best) / 2;
    }

    private static int scales(float x, float y, int a, int b) {
        for (int r = (int) Math.floor(y); r >= (int) Math.floor(y) - 1; r--) {   // the higher rows lie over the lower ones
            float dx = frac(x + ((r & 1) == 0 ? 0 : 0.5f)) - 0.5f, dy = (y - r) * 0.6f, d = (float) Math.sqrt(dx * dx + dy * dy);
            boolean top = r == (int) Math.floor(y) - 1;
            if (top && d < 0.68f || !top) { if (top || !above(x, y, r - 1)) return d > (top ? 0.6f : 0.6f) ? b : mix(b, a, 0.35f + clamp(d)); }
        }
        return a;
    }

    private static boolean above(float x, float y, int r) {
        float dx = frac(x + ((r & 1) == 0 ? 0 : 0.5f)) - 0.5f, dy = (y - r) * 0.6f;
        return Math.sqrt(dx * dx + dy * dy) < 0.68f;
    }

    private static float flame(float x, float shift, float t) {
        float p = (x + shift) / 2.1f, f = frac(p);
        float tall = 4.5f + 5.5f * noise((int) Math.floor(p), 11) + (t == 0 ? 0 : 1.5f * (float) (Math.sin((t * 2 + noise((int) Math.floor(p), 12)) * 2 * Math.PI) - Math.sin(noise((int) Math.floor(p), 12) * 2 * Math.PI))), lean = f < 0.62f ? f / 0.62f : (1 - f) / 0.38f;
        return 2.2f + (tall - 2.2f) * lean * lean;
    }

    /** The same "random" number from 0 to 1 for a place, every time. */
    private static float noise(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535f;
    }

    private static float cloud(float x, float y) {
        float sum = 0, part = 0.55f;
        for (int i = 0; i < 3; i++) {
            int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
            float fx = smooth(x - ix), fy = smooth(y - iy);
            sum += part * ((noise(ix, iy) * (1 - fx) + noise(ix + 1, iy) * fx) * (1 - fy) + (noise(ix, iy + 1) * (1 - fx) + noise(ix + 1, iy + 1) * fx) * fy);
            part /= 2;
            x *= 2.1f;
            y *= 2.1f;
        }
        return sum;
    }

    private static boolean odd(float v) { return ((int) Math.floor(v) & 1) == 1; }

    private static float frac(float v) { return v - (float) Math.floor(v); }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }

    private static int mix(int a, int b, float t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        int n = Math.round(t * 256), m = 256 - n;
        return 0xFF000000 | ((a & 0xFF00FF) * m + (b & 0xFF00FF) * n >>> 8 & 0xFF00FF) | ((a & 0xFF00) * m + (b & 0xFF00) * n >>> 8 & 0xFF00);
    }

    // ------------------------------------------------------------------ small pictures to pick from

    /** Pictures of every pattern in these colours under each other, w x h dots each. */
    public static int[] patterns(JsonObject c, int w, int h) {
        int[] px = new int[w * h * STYLES.length];
        for (int i = 0; i < STYLES.length; i++) {
            Look k = new Look(color(c, "a", 0x22C3E6), color(c, "b", 0x0F1620), color(c, "c", 0xFFFFFF), STYLES[i], 1, 0, 1, List.of(), "", "", "", 0, 0, 0, 0, 0, 0, false, false, null, Anim.of(new JsonObject()));
            System.arraycopy(face(k, w, h), 0, px, i * w * h, w * h);
        }
        return px;
    }

    public static String[] symbols() { return CapeMarks.symbols().toArray(new String[0]); }

    /** Pictures of every symbol in white under each other, n x n dots each. */
    public static int[] symbols(int n) {
        List<String> all = CapeMarks.symbols();
        int[] px = new int[n * n * all.size()];
        for (int i = 0; i < all.size(); i++) {
            CapeMarks.Mask m = CapeMarks.symbol(all.get(i));
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                float in = 0;
                for (int j = 0; j < 4; j++) in += m.at((x + 0.25f + j % 2 * 0.5f) / n, (y + 0.25f + j / 2 * 0.5f) / n) / 4;
                px[(i * n + y) * n + x] = Math.round(in * 255) << 24 | 0xFFFFFF;
            }
        }
        return px;
    }

    /** What the person typed, with only the letters that can be written on a cape. */
    public static String writable(String s) {
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) if (CapeMarks.canWrite(ch)) b.append(ch);
        return b.toString();
    }

    /** Where a cape's symbols and words are, in order. */
    public static List<Sticker> stickers(JsonObject c) { return Look.of(c).stickers; }

    /** Its picture, or null. */
    public static Photo photo(JsonObject c) { return Photo.of(c); }

    public static boolean moves(JsonObject c) { return Look.of(c).moves(); }

    /** The cape as a file: one picture, or all of a moving one under each other. The same files can be put on a cape again. */
    public static byte[] file(JsonObject c) {
        Look k = Look.of(c);
        int n = k.frames(), s = k.moves() ? 8 : S, one = 64 * s * 32 * s;
        int[] all = new int[one * n];
        for (int i = 0; i < n; i++) System.arraycopy(paint(k, (float) i / n, s), 0, all, i * one, one);
        for (int i = 0; i < all.length; i++) if (all[i] >>> 24 == 0) all[i] = 0;
        return Png.write(all, 64 * s, 32 * s * n);
    }

}
