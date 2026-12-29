package vantage.badge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import vantage.remote.Live;

import java.util.ArrayList;
import java.util.List;

import static vantage.badge.CapeArt.clamp;
import static vantage.badge.CapeArt.cloud;
import static vantage.badge.CapeArt.frac;
import static vantage.badge.CapeArt.mix;
import static vantage.badge.CapeArt.noise;
import static vantage.badge.CapeArt.smooth;

/** What moves over a whole cape: snow, embers, lightning and the rest (1.3.17-beta.11). Every one is back where it began after a round. */
public final class CapeEffects {
    private CapeEffects() {}

    /** The most on one cape. */
    public static final int MOST = 4;

    /** An effect and the colour it starts with. */
    public record Kind(String name, int color) {}

    public static final List<Kind> KINDS = List.of(new Kind("Shine", 0xFFFFFF), new Kind("Sparkles", 0xFFFFFF), new Kind("Edge lights", 0xFFFFFF), new Kind("Snow", 0xFFFFFF),
            new Kind("Rain", 0xA5D8FF), new Kind("Embers", 0xFF9A3C), new Kind("Bubbles", 0xBFEFFF), new Kind("Hearts", 0xFF6B9D), new Kind("Leaves", 0xE08A2E), new Kind("Confetti", 0xFF5555),
            new Kind("Fireflies", 0xE6FF7A), new Kind("Shooting stars", 0xFFFFFF), new Kind("Lightning", 0xCDE7FF), new Kind("Aurora", 0x4ADE80), new Kind("Smoke", 0xC8CED8), new Kind("Scan line", 0x7DF9FF),
            new Kind("Ripple", 0xFFFFFF), new Kind("Pulse", 0xFFFFFF), new Kind("Wave", 0xFFFFFF), new Kind("Glitch", 0x22D3EE));

    static Kind kind(String name) {
        for (Kind k : KINDS) if (k.name.equals(name)) return k;
        return null;
    }

    /** The ones that move the cape itself, so they have no colour. */
    public static boolean colourless(String name) { return name.equals("Wave") || name.equals("Glitch") || name.equals("Confetti"); }

    /** One on a cape. amount and size: 1 is normal. speed: how often it goes round while the cape does once. */
    record Effect(String kind, int color, float amount, float size, int speed) {}

    /** What a cape has. Before 1.3.17-beta.11 there were three, each with a switch of its own. */
    static List<Effect> of(JsonObject anim) {
        List<Effect> out = new ArrayList<>();
        if (anim.get("fx") instanceof JsonArray a) {
            for (JsonElement e : a) if (e instanceof JsonObject o && kind(Live.str(o, "k")) != null && out.size() < MOST)
                out.add(new Effect(Live.str(o, "k"), CapeArt.color(o, "col", kind(Live.str(o, "k")).color), CapeArt.number(o, "n", 100, 10, 300) / 100f, CapeArt.number(o, "s", 100, 25, 300) / 100f, (int) CapeArt.number(o, "sp", 1, 1, 4)));
        } else for (String[] old : OLD) if (Live.bool(anim, old[0])) out.add(new Effect(old[1], 0xFFFFFFFF, 1, 1, 1));
        return List.copyOf(out);
    }

    static final String[][] OLD = {{"shine", "Shine"}, {"spark", "Sparkles"}, {"edge", "Edge lights"}};

    /** Everything over a cape at one moment, ready to be asked for any place on it. */
    static final class Over {
        private final List<Effect> all;
        private final float t, edgeWidth;
        private final int edgeColor;
        /** Per effect: for each thing that flies around its x, y, size, how bright, a turn and a colour. */
        private final float[][] things;

        private static final int N = 6;

        Over(List<Effect> all, float t, float edgeWidth, int edgeColor) {
            this.all = all;
            this.t = t;
            this.edgeWidth = edgeWidth;
            this.edgeColor = edgeColor;
            things = new float[all.size()][];
            for (int i = 0; i < things.length; i++) things[i] = place(all.get(i), i * 977);
        }

        static Over of(CapeArt.Look k, float t, int edgeColor) { return k.anim().effects().isEmpty() ? null : new Over(k.anim().effects(), t, k.edgeWidth(), edgeColor); }

        private float[] place(Effect e, int seed) {
            int base = switch (e.kind) {
                case "Sparkles" -> 22;
                case "Snow" -> 34;
                case "Rain" -> 30;
                case "Embers", "Confetti" -> 26;
                case "Bubbles", "Fireflies" -> 14;
                case "Hearts", "Leaves" -> 10;
                case "Shooting stars" -> 4;
                default -> 0;
            };
            int n = base == 0 ? 0 : Math.max(1, Math.round(base * e.amount));
            float[] p = new float[n * N];
            for (int i = 0; i < n; i++) {
                int j = seed + i * 3, o = i * N;
                float a = noise(j, 71), b = noise(j, 72), c = noise(j, 73), d = noise(j, 74), turn = (float) (2 * Math.PI);
                int rounds = e.speed * (d > 0.6f ? 2 : 1);   // whole rounds, so it ends where it began
                float way = frac(b + t * rounds), sway = (float) Math.sin((t * e.speed + c) * turn);
                float x = 0.2f + 9.6f * a, y = -1 + 18 * way, size = 0.6f + 0.7f * c, light = 1, spin = (t * rounds + c) * turn, extra = d;
                switch (e.kind) {
                    case "Sparkles" -> { x = 0.4f + 9.2f * a; y = 0.4f + 15.2f * b; light = (float) Math.pow(Math.max(0, Math.sin((t * e.speed + c) * turn)), 3) * (0.55f + 0.45f * d); size = 1; }
                    case "Snow" -> x += 0.5f * sway;
                    case "Rain" -> y = -1.5f + 19 * frac(b + t * (rounds + e.speed * 2));
                    case "Embers" -> { y = 16.5f - 17.5f * way; x += 0.55f * sway; light = (1 - way) * (0.7f + 0.3f * (float) Math.sin((t * e.speed * 5 + c) * turn)); }
                    case "Bubbles" -> { y = 17 - 18 * way; x += 0.35f * sway; light = 0.9f; }
                    case "Hearts" -> { y = 17 - 18 * way; x += 0.4f * sway; light = Math.min(1, (1 - way) * 2.2f); spin = 0.25f * sway; }
                    case "Leaves" -> x += 1.1f * sway;
                    case "Fireflies" -> { x = 5 + 4.6f * (float) Math.sin((t * e.speed + a) * turn + 3 * c); y = 8 + 7.4f * (float) Math.sin((t * rounds + b) * turn + 5 * d); light = 0.35f + 0.65f * Math.max(0, (float) Math.sin((t * e.speed * 3 + c) * turn)); }
                    case "Shooting stars" -> { float go = frac(t * e.speed + b) / 0.55f; x = -3 + 17 * go; y = -2 + 11 * a + 6.5f * go; light = go < 1 ? 1 : 0; }
                    default -> {}
                }
                p[o] = x; p[o + 1] = y; p[o + 2] = size * e.size; p[o + 3] = light; p[o + 4] = spin; p[o + 5] = extra;
            }
            return p;
        }

        /** How far this row of the cape is pushed aside. */
        float push(float y) {
            float out = 0;
            for (Effect e : all) {
                if (e.kind.equals("Wave")) out += 0.4f * e.amount * (float) Math.sin(t * e.speed * 2 * Math.PI - y * 0.75f / e.size) * Math.min(1, y / 5);
                if (e.kind.equals("Glitch")) {
                    int step = (int) (t * e.speed * 12) % 12, row = (int) Math.floor(y / (1.1f * e.size));
                    if (noise(step, 5) > 0.45f && noise(row, step + 31) > 0.72f) out += (noise(row, step + 57) - 0.5f) * 4 * e.amount;
                }
            }
            return out;
        }

        boolean pushes() {
            for (Effect e : all) if (e.kind.equals("Wave") || e.kind.equals("Glitch")) return true;
            return false;
        }

        int over(int c, float x, float y) {
            for (int i = 0; i < things.length; i++) {
                Effect e = all.get(i);
                c = switch (e.kind) {
                    case "Shine" -> {
                        float r = frac(t * e.speed);
                        if (r >= 0.6f) yield c;
                        float d = (x + y * 0.55f - (-3 + 25 * r / 0.6f)) / (1.1f * e.size);
                        yield mix(c, e.color, Math.min(1, 0.6f * e.amount) * (float) Math.exp(-d * d));
                    }
                    case "Edge lights" -> edge(e, c, x, y);
                    case "Lightning" -> lightning(e, c, x, y);
                    case "Aurora" -> {
                        float a = (float) (t * e.speed * 2 * Math.PI), top = 5.5f * e.size + 1.6f * (float) Math.sin(x * 0.7 + a) + 0.9f * (float) Math.sin(x * 1.5 - a);
                        float in = y < top ? smooth(clamp(y / top)) : (float) Math.exp(-(y - top) * 1.4f), rays = 0.65f + 0.35f * (float) Math.sin(x * 4.2 + Math.sin(a) * 1.5);
                        yield light(c, e.color, Math.min(0.9f, 0.6f * e.amount * in * rays));
                    }
                    case "Smoke" -> {
                        double a = t * e.speed * 2 * Math.PI;
                        float n = cloud(x * 0.5f / e.size + (float) Math.cos(a), y * 0.4f / e.size + (float) Math.sin(a) + 3), up = clamp((y - 5) / 11);
                        yield mix(c, e.color, Math.min(0.95f, smooth(clamp((n - 0.28f) * 2.6f)) * up * e.amount));
                    }
                    case "Scan line" -> {
                        float d = y - (-1 - e.size + (17 + 6 * e.size) * frac(t * e.speed)), at = d > 0 ? (float) Math.exp(-d * 7 / e.size) : (float) Math.exp(d * 0.9f / e.size);
                        yield light(c, e.color, Math.min(1, e.amount * (0.75f * at + (frac(y * 2) < 0.5f ? 0.07f : 0))));
                    }
                    case "Ripple" -> {
                        float far = (float) Math.hypot(x - 5, y - 8), wide = 2.6f * e.size, d = (frac(far / wide - t * e.speed) - 0.5f) * wide;
                        yield light(c, e.color, Math.min(1, 0.5f * e.amount * (float) Math.exp(-d * d * 22) * clamp(1.15f - far / 10)));
                    }
                    case "Pulse" -> light(c, e.color, Math.min(1, 0.35f * e.amount * (0.5f - 0.5f * (float) Math.cos(t * e.speed * 2 * Math.PI))));
                    case "Wave", "Glitch" -> c;
                    default -> flying(e, things[i], c, x, y);
                };
            }
            return c;
        }

        private static int flying(Effect e, float[] p, int c, float x, float y) {
            for (int i = 0; i < p.length; i += N) {
                float dx = x - p[i], dy = y - p[i + 1], s = p[i + 2], on = p[i + 3], far = e.kind.equals("Shooting stars") ? 4.5f * Math.max(1, s) : 1.1f * Math.max(1, s);
                if (on < 0.03f || Math.abs(dx) > far || Math.abs(dy) > far) continue;
                switch (e.kind) {
                    case "Sparkles" -> {
                        float ax = Math.abs(dx) / s, ay = Math.abs(dy) / s;
                        if (ax > 0.9f || ay > 0.9f) continue;
                        float ray = Math.max(0, 1 - (ax + ay) / (0.85f * on)) * (float) Math.exp(-Math.min(ax, ay) * 14) + (float) Math.exp(-(ax * ax + ay * ay) * 45);
                        c = mix(c, e.color, Math.min(1, ray * on));
                    }
                    case "Rain" -> c = mix(c, e.color, 0.75f * soft(Math.abs(dx), 0.06f * s, 0.05f) * clamp(dy < 0 ? 1 + dy / (1.1f * s) : 1 - dy * 8));
                    case "Embers" -> { float d = (dx * dx + dy * dy) / (s * s); c = light(c, e.color, Math.min(1, on * ((float) Math.exp(-d * 60) * 1.3f + 0.4f * (float) Math.exp(-d * 9)))); }
                    case "Fireflies" -> { float d = (dx * dx + dy * dy) / (s * s); c = light(c, e.color, Math.min(1, on * ((float) Math.exp(-d * 90) * 1.3f + 0.5f * (float) Math.exp(-d * 10)))); }
                    case "Bubbles" -> {
                        float d = (float) Math.hypot(dx, dy), r = 0.42f * s;
                        c = mix(c, e.color, on * Math.max(0.75f * soft(Math.abs(d - r), 0.05f, 0.05f), Math.max(d < r ? 0.14f : 0, soft((float) Math.hypot(dx + r * 0.4f, dy + r * 0.4f), 0.07f * s, 0.05f))));
                    }
                    case "Hearts" -> {
                        float r = s * 1.1f, cos = (float) Math.cos(p[i + 4]), sin = (float) Math.sin(p[i + 4]);
                        c = mix(c, e.color, on * CapeMarks.symbol("Heart").at((dx * cos + dy * sin) / r + 0.5f, (dy * cos - dx * sin) / r + 0.5f));
                    }
                    case "Leaves" -> {
                        float cos = (float) Math.cos(p[i + 4]), sin = (float) Math.sin(p[i + 4]), u = (dx * cos + dy * sin) / (0.55f * s), v = (dy * cos - dx * sin) / (0.24f * s), d = Math.abs(v) - (1 - u * u);
                        c = mix(c, mix(e.color, 0xFF000000, 0.35f * p[i + 5]), Math.abs(u) > 1 ? 0 : clamp(-d * 4));
                    }
                    case "Confetti" -> {
                        float cos = (float) Math.cos(p[i + 4] * 0.5f + i), sin = (float) Math.sin(p[i + 4] * 0.5f + i), u = dx * cos + dy * sin, v = dy * cos - dx * sin;
                        c = mix(c, CapeArt.hue(0xFFF04A5A, p[i + 5]), soft(Math.max(Math.abs(u) / 1.9f, Math.abs(v)), 0.13f * s, 0.05f));
                    }
                    case "Shooting stars" -> {   // it flies along (17, 6.5), its tail behind it
                        float along = dx * 0.934f + dy * 0.357f, side = Math.abs(dy * 0.934f - dx * 0.357f);
                        float tail = along > 0 ? (float) Math.exp(-along * 12) : clamp(1 + along / (4.2f * s));
                        c = light(c, e.color, Math.min(1, tail * tail * (float) Math.exp(-side * side * 160 / (s * s)) * 1.2f));
                    }
                    default -> c = mix(c, e.color, 0.95f * soft((float) Math.hypot(dx, dy), 0.17f * s, 0.12f));
                }
            }
            return c;
        }

        private int edge(Effect e, int c, float x, float y) {
            float w = Math.max(0.55f, edgeWidth) * e.size, in = Math.min(Math.min(x, 10 - x), Math.min(y, 16 - y));
            if (in >= w * 1.6f) return c;
            float way = in == y ? x : in == 10 - x ? 10 + y : in == 16 - y ? 26 + 10 - x : 36 + 16 - y;   // once around is 52
            float behind = frac(t * e.speed * 2 - way / 26);   // two lights, one on each side
            float light = Math.max((float) Math.exp(-behind * 7 / e.amount), (float) Math.exp(-(1 - behind) * 40)) * clamp((w * 1.6f - in) / (w * 0.6f));
            boolean white = (e.color & 0xFFFFFF) == 0xFFFFFF;
            return mix(c, white && edgeWidth <= 0 ? mix(edgeColor, 0xFFFFFFFF, 0.35f) : e.color, light * 0.95f);
        }

        /** Three strikes a round, each with its own way down. */
        private int lightning(Effect e, int c, float x, float y) {
            float r = frac(t * e.speed) * 3;
            int strike = (int) r;
            float since = r - strike, on = since < 0.1f ? 1 : since < 0.16f ? 0.25f : since < 0.26f ? 0.85f : Math.max(0, 1 - (since - 0.26f) * 4) * 0.8f;
            if (on < 0.02f) return c;
            float from = 2 + 6 * noise(strike, 91), p = y / 1.6f;
            int i = (int) Math.floor(p);
            float f = p - i, at = from + (jag(strike, i) * (1 - f) + jag(strike, i + 1) * f) * 2.4f, d = Math.abs(x - at) / e.size;
            float bolt = (float) Math.exp(-d * d * 90) + 0.35f * (float) Math.exp(-d * 1.8f);
            if (y > 5 && y < 11) {   // a branch to the side
                float side = at + (y - 5) * (noise(strike, 92) > 0.5f ? 0.65f : -0.65f), b = Math.abs(x - side) / e.size;
                bolt = Math.max(bolt, (float) Math.exp(-b * b * 200) * clamp((11 - y) / 4));
            }
            return light(c, e.color, Math.min(1, on * (bolt + 0.12f) * e.amount));
        }

        private static float jag(int strike, int i) { return noise(i * 7 + strike * 131, 93) - 0.5f; }

        /** 1 inside r, then down to 0 over the next bit. */
        private static float soft(float d, float r, float over) { return clamp(1 - (d - r) / over); }
    }

    /** Light of this colour on another one: it only gets brighter. */
    static int light(int under, int c, float t) { return t <= 0 ? under : mix(under, CapeArt.blend(under, c, "Screen"), t); }
}
