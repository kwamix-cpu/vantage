package vantage.badge;

import com.google.gson.JsonObject;
import vantage.remote.Live;

import static vantage.badge.Wings.H;
import static vantage.badge.Wings.HIGH;
import static vantage.badge.Wings.LEFT;
import static vantage.badge.Wings.TOP;
import static vantage.badge.Wings.W;
import static vantage.badge.Wings.WIDE;

/**
 * Someone's own picture on wings (1.3.18). own: it's a picture of wings, which keep their own shape; otherwise it fills the shape of ours.
 * l, t, r, b: which part of it is one (left) wing, in 10000ths, and root: how far down that part it joins the back. The rest is what the
 * owner changed: x, y, s, wide in percent, turn in degrees. ours: it's laid out like our own pictures, bone and all.
 * frames: how many parts a GIF has. They're under each other, and t and b are in the first, so older versions show that one.
 */
public record WingsPhoto(String id, int frames, boolean own, boolean ours, int cut, int l, int t, int r, int b, int root, int x, int y, int s, int wide, int turn, boolean flip, boolean crisp, boolean bones, int bone) {
    private static final int ALL = 10_000;

    static WingsPhoto of(JsonObject w) {
        if (!(w.get("photo") instanceof JsonObject o) || Live.str(o, "id").isEmpty()) return null;
        int l = n(o, "l", 0, 0, ALL - 1), t = n(o, "t", 0, 0, ALL - 1);
        return new WingsPhoto(Live.str(o, "id"), n(o, "n", 1, 1, CapePictures.MOST_FRAMES), Live.bool(o, "own"), Live.bool(o, "ours"), n(o, "cut", 0, 0, 100), l, t, n(o, "rt", ALL, l + 1, ALL), n(o, "b", ALL, t + 1, ALL), n(o, "root", ALL / 2, 0, ALL),
                n(o, "x", 0, -100, 100), n(o, "y", 0, -100, 100), n(o, "s", 100, 10, 400), n(o, "wide", 100, 25, 400), n(o, "r", 0, 0, 359),
                Live.bool(o, "flip"), Live.bool(o, "crisp"), Live.bool(o, "bones"), Live.color(o, "bc", 0x1B1220) & 0xFFFFFF);
    }

    private static int n(JsonObject o, String k, int def, int least, int most) { return Wings.Design.n(o, k, def, least, most); }

    /** Whether the picture itself is here. Asks for it when it isn't. */
    public boolean here() { return CapePictures.get(id) != null; }

    // ------------------------------------------------------------------ what a new picture is

    /** Looks at a picture and says how it goes on: wings as they are, anything else on the shape of ours. */
    public static JsonObject place(CapePictures.Pic p, int frames) {
        if (empty(all(p, frames, 0)) > 0.12) return place(p, frames, true, 0);
        int[] cut = all(p, frames, 20);
        double now = empty(cut);
        boolean own = now > 0.25 && now < 0.95 && box(cut, p.w(), p.h() / frames) != null;   // wings on a plain background
        return place(p, frames, own, own ? 20 : 0);
    }

    /** The same, when the owner says what it is. */
    public static JsonObject place(CapePictures.Pic p, int frames, boolean own, int cut) {
        JsonObject o = new JsonObject();
        o.addProperty("id", p.id());
        if (cut > 0) o.addProperty("cut", cut);
        if (frames > 1) o.addProperty("n", frames);
        if (Math.max(p.w(), p.h() / frames) <= 128) o.addProperty("crisp", true);
        int w = p.w(), h = p.h() / frames;
        int[] px = all(p, frames, cut), box = own ? box(px, w, h) : null;
        if (box == null) { o.addProperty("bones", true); return o; }
        o.addProperty("own", true);
        if (pair(px, w, box)) box = box(px, w, h, 0, (box[0] + box[2]) / 2);
        int[] ours = ours(px, w, h, box);
        if (ours != null) { box = ours; o.addProperty("ours", true); }
        o.addProperty("l", box[0] * ALL / w);
        o.addProperty("t", box[1] * ALL / p.h());
        o.addProperty("rt", (box[2] * ALL + w - 1) / w);
        o.addProperty("b", (box[3] * ALL + p.h() - 1) / p.h());
        long sum = 0, all = 0;   // where the end at the back is
        for (int y = box[1]; y < box[3]; y++) for (int x = box[2] - Math.max(1, (box[2] - box[0]) / 25); x < box[2]; x++) if (px[y * w + x] >>> 24 > 127) { sum += y; all++; }
        if (ours != null) o.addProperty("root", Math.round((WingsLayer.ROOT_Y - TOP) * ALL / HIGH));
        else if (all > 0) o.addProperty("root", (int) ((sum / (double) all + 0.5 - box[1]) * ALL / (box[3] - box[1])));
        return o;
    }

    /** All parts of it on top of each other, so what's found has room for every one. cut: how much of the background goes first. */
    private static int[] all(CapePictures.Pic p, int frames, int cut) {
        int h = p.h() / frames, n = p.w() * h;
        int[] out = null;
        for (int f = 0; f < frames; f++) {
            int[] px = java.util.Arrays.copyOfRange(p.px(), f * n, (f + 1) * n);
            if (cut > 0) CapePictures.cut(px, p.w(), h, cut);
            if (out == null) out = px;
            else for (int i = 0; i < n; i++) if (px[i] >>> 24 > out[i] >>> 24) out[i] = px[i];
        }
        return out;
    }

    private static double empty(int[] px) {
        int n = 0;
        for (int c : px) if (c >>> 24 < 32) n++;
        return n / (double) px.length;
    }

    private static int[] box(int[] px, int w, int h) { return box(px, w, h, 0, w); }

    /** Left, top, right and bottom of what's in it, or null when that's nothing. */
    private static int[] box(int[] px, int w, int h, int from, int to) {
        int[] b = {w, h, 0, 0};
        for (int y = 0; y < h; y++) for (int x = from; x < to; x++) if (px[y * w + x] >>> 24 > 40) {
            b[0] = Math.min(b[0], x);
            b[1] = Math.min(b[1], y);
            b[2] = Math.max(b[2], x + 1);
            b[3] = Math.max(b[3], y + 1);
        }
        return b[2] - b[0] < 4 || b[3] - b[1] < 4 ? null : b;
    }

    /** Whether it's two wings beside each other: the right half has the shape of the left one, mirrored. */
    static boolean pair(int[] px, int w, int[] b) {
        if (b[2] - b[0] < (b[3] - b[1]) * 1.1) return false;
        int both = 0, any = 0;
        for (int y = b[1]; y < b[3]; y++) for (int x = b[0]; x < (b[0] + b[2]) / 2; x++) {
            boolean one = px[y * w + x] >>> 24 > 100, two = px[y * w + b[0] + b[2] - 1 - x] >>> 24 > 100;
            if (one || two) any++;
            if (one && two) both++;
        }
        return both > any * 0.75;
    }

    /** When this wing has the shape of ours, so ours was drawn over: the place in it that ours are drawn from. Otherwise null. */
    private static int[] ours(int[] px, int w, int h, int[] b) {
        if (Math.abs((b[2] - b[0]) * (float) HIGH / WIDE / (b[3] - b[1]) - 1) > 0.1f) return null;
        for (String name : Wings.LOOKS) {
            int[] look = Wings.look(name), one = box(look, W, H, 0, W / 2);
            int both = 0, any = 0, high = one[3] - one[1], wide = one[2] - one[0];
            for (int y = 0; y < high; y += 2) for (int x = 0; x < wide; x += 2) {
                boolean here = look[(one[1] + y) * W + one[0] + x] >>> 24 > 100, there = px[(b[1] + y * (b[3] - b[1]) / high) * w + b[0] + x * (b[2] - b[0]) / wide] >>> 24 > 100;
                if (here || there) any++;
                if (here && there) both++;
            }
            if (both <= any * 0.93) continue;
            float sx = (b[2] - b[0]) / (float) wide, sy = (b[3] - b[1]) / (float) high;
            int x = Math.round(b[0] - (one[0] - LEFT) * sx), y = Math.round(b[1] - (one[1] - TOP) * sy), x2 = Math.round(x + WIDE * sx), y2 = Math.round(y + HIGH * sy);
            return x < 0 || y < 0 || x2 > w || y2 > h ? b : new int[]{x, y, x2, y2};
        }
        return null;
    }

    // ------------------------------------------------------------------ painting it

    /** The wings with this picture. look: ours, which gives the shape when the picture isn't wings. */
    int[] paint(int[] look, int part) {
        CapePictures.Pic p = CapePictures.get(id);
        CapePictures.Ready pic = CapePictures.ready(id, frames, cut, 1, false);
        if (p == null || pic == null) return look;
        float l = this.l / (float) ALL, t = this.t / (float) ALL, pw = (r - this.l) / (float) ALL, ph = (b - this.t) / (float) ALL, iw = pw * p.w(), ih = ph * p.h();
        float fit = own ? Math.min(WIDE / iw, HIGH / ih) : Math.max(WIDE / iw, HIGH / ih), w = iw * fit, h = ih * fit;
        float mx = own ? LEFT + WIDE - w / 2 : LEFT + WIDE / 2f, my = own ? Math.max(TOP + h / 2, Math.min(TOP + HIGH - h / 2, WingsLayer.ROOT_Y + h / 2 - h * root / ALL)) : TOP + HIGH / 2f;
        mx += x * WIDE / 100f;
        my += y * HIGH / 100f;
        w *= s * wide / 10_000f;
        h *= s / 100f;
        float cos = (float) Math.cos(Math.toRadians(turn)), sin = (float) Math.sin(Math.toRadians(turn));
        int[] out = new int[W * H];
        for (int j = TOP; j < TOP + HIGH; j++) for (int i = LEFT; i < LEFT + WIDE; i++) {
            int under = own ? 0 : look[j * W + i], see = own ? 255 : under >>> 24;
            if (see == 0) continue;
            float dx = i + 0.5f - mx, dy = j + 0.5f - my, u = (dx * cos + dy * sin) / w + 0.5f, v = (dy * cos - dx * sin) / h + 0.5f;
            int c = u < 0 || u >= 1 || v < 0 || v >= 1 ? 0 : pic.at(part % frames, l + (flip ? 1 - u : u) * pw, (t + v * ph) * frames, w / pw, crisp, false);
            c = own ? c : over(under | 0xFF000000, c) & 0xFFFFFF | see << 24;
            if (bones && c >>> 24 > 0) c = over(c, Math.round(255 * bone(i + 0.5f, j + 0.5f)) << 24 | bone) & 0xFFFFFF | c & 0xFF000000;
            out[j * W + i] = c;
            out[j * W + W - 1 - i] = c;
        }
        return out;
    }

    private static int over(int under, int c) {
        int a = c >>> 24;
        if (a == 255) return c;
        int now = 0xFF000000;
        for (int k = 0; k <= 16; k += 8) now |= ((c >> k & 255) * a + (under >> k & 255) * (255 - a) + 127) / 255 << k;
        return now;
    }

    /** How much of a bone is on this dot. */
    private static float bone(float x, float y) {
        float far = Math.min(far(x, y, WingsLayer.ROOT_X, WingsLayer.ROOT_Y, WingsLayer.WRIST_X, WingsLayer.WRIST_Y),
                Math.min(far(x, y, WingsLayer.WRIST_X, WingsLayer.WRIST_Y, WingsLayer.TIP_X, WingsLayer.TIP_Y), far(x, y, WingsLayer.WRIST_X, WingsLayer.WRIST_Y, WingsLayer.SPAR_X, WingsLayer.SPAR_Y)));
        return Math.max(0, Math.min(1, 7.5f - far));
    }

    private static float far(float x, float y, float ax, float ay, float bx, float by) {
        float dx = bx - ax, dy = by - ay, at = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
        return (float) Math.hypot(x - ax - dx * at, y - ay - dy * at);
    }
}
