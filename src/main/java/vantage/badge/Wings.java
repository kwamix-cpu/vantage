package vantage.badge;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import vantage.compat.Gfx;
import vantage.config.Prefs;
import vantage.remote.Live;

import java.io.InputStream;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Wings that flap on a Vantage player's back (1.3.18). KwamiX's design: its pictures, shape and way of flapping. {@link WingsLayer} draws them. */
public final class Wings {
    private Wings() {}

    /** The pictures wings can have, and what they're called. */
    public static final List<String> LOOKS = List.of("rose", "crimson", "frost"), NAMES = List.of("Rose", "Crimson night", "Moon frost");

    // The picture has both wings; each half is drawn from the left one. Where that is, in dots.
    public static final int W = 1024, H = 512, LEFT = 36, TOP = 80, WIDE = 408, HIGH = 296;

    /** A picture in changed colours: hue in degrees, the others in percent. own: someone's own picture, or null. */
    public record Paint(String look, int hue, int sat, int lit, WingsPhoto own, Anim anim) {
        Paint(String look, int hue, int sat, int lit, WingsPhoto own) { this(look, hue, sat, lit, own, Anim.STILL); }

        private int parts() { return own == null ? 1 : own.frames(); }

        /** Whether anything on it moves (1.3.18-beta.14). */
        public boolean moves() { return anim.rainbow || !anim.effects.isEmpty() || parts() > 1; }

        /** How many pictures one round needs: enough to look smooth, few enough to keep. */
        int frames() {
            if (!moves()) return 1;
            if (!anim.rainbow && anim.effects.isEmpty()) return parts();
            int fast = 1;
            for (CapeEffects.Effect e : anim.effects) fast = Math.max(fast, e.speed());
            int n = Math.max(12, Math.min(48, Math.max(anim.ms * 16 / 1000, fast > 1 ? fast * 14 : 0)));
            return parts() * Math.max(1, Math.round(n / (float) parts()));   // a GIF's parts all show equally long
        }
    }

    /** What moves on the picture, all together in rounds of so many milliseconds. rainbow: the colours go round. */
    public record Anim(boolean rainbow, List<CapeEffects.Effect> effects, int ms) {
        static final Anim STILL = new Anim(false, List.of(), 0);

        static Anim of(JsonObject w, boolean gif) {
            JsonObject o = w.get("anim") instanceof JsonObject a ? a : new JsonObject();
            List<CapeEffects.Effect> fx = CapeEffects.of(o);
            boolean rainbow = Live.bool(o, "rainbow");
            return fx.isEmpty() && !rainbow && !gif ? STILL : new Anim(rainbow, fx, Wings.ms(o));
        }
    }

    private static int ms(JsonObject anim) { return Design.n(anim, "sec", 40, 5, 200) * 100; }

    /** What can be changed about wings: only how they look. Where they sit and how they flap is the same for everyone. */
    public record Design(Paint paint, boolean glow) {
        public static final Design PLAIN = of(null);

        public static Design of(JsonObject item) {
            JsonObject w = item != null && item.get("w") instanceof JsonObject o ? o : new JsonObject();
            String look = Live.str(w, "look");
            WingsPhoto own = WingsPhoto.of(w);
            return new Design(new Paint(LOOKS.contains(look) ? look : LOOKS.get(0), Math.floorMod(n(w, "hue", 0, 0, 360), 360), n(w, "sat", 100, 0, 200), n(w, "lit", 100, 30, 170), own, Anim.of(w, own != null && own.frames() > 1)), Live.bool(w, "glow"));
        }

        static int n(JsonObject o, String k, int def, int least, int most) { return o.has(k) ? (int) Math.max(least, Math.min(most, Live.num(o, k))) : def; }

        /** Whether these have the shape of our wings: a picture of whole wings has its own. */
        public boolean ourShape() { return paint.own == null || paint.own.bones() || paint.own.ours(); }
    }

    // Measured frame by frame in KwamiX's video of the wings these should move like. 40 ticks, 2 seconds, for a whole flap.

    private static double turn(float t) { return t * Math.PI / 20; }

    /** How far up the wings are, in degrees. t: the game's ticks. */
    static float flapAt(float t) { return 16 + 40 * (float) Math.sin(turn(t)); }

    /** How far they point back, in degrees: most when they're down. */
    static float sweepAt(float t) { return 38 - 9.5f * (float) Math.sin(turn(t)); }

    /** How far the back edge is up, in degrees: least on the way up. */
    static float tiltAt(float t) { return 7.5f - 13 * (float) Math.cos(turn(t) - 0.34); }

    /** How far the tips are bent up, in degrees: most on the way up. */
    static float foldAt(float t) { return 21.5f + 43 * (float) Math.sin(turn(t) + 1.93); }

    /** Wings with their picture, ready to draw: the left one, WIDE x HIGH. */
    public record Worn(Design design, Identifier tex) {
        /** Both flat, their middle at x, each one wide and high. */
        public void draw(Gfx g, int x, int top, int one, int high) {
            g.blit(tex, x - one, top, one, high, 0, 0, WIDE, HIGH, WIDE, HIGH, 0xFFFFFFFF);
            g.blit(tex, x, top, one, high, WIDE, 0, -WIDE, HIGH, WIDE, HIGH, 0xFFFFFFFF);
        }
    }

    /** What the game remembers about a player for one frame: with their wings. */
    public interface Wearer {
        Worn vantage$wings();
        void vantage$wings(Worn w);
    }

    /** What this player has on their back, or null. Render thread. */
    public static Worn of(Object who) {
        if (!(who instanceof Player p) || NickHider.hideSkin(p.getUUID())) return null;
        JsonObject o = Live.wings(p.getUUID());
        return o == null ? null : of(o);
    }

    /** Wings that don't change any more. Null until their picture is there. */
    public static Worn of(JsonObject item) {
        Design d = READY.get(item);
        if (d == null) {
            if (READY.size() > 500) READY.clear();
            READY.put(item, d = Design.of(item));
        }
        Identifier tex = texture(d.paint);
        return tex == null ? null : new Worn(d, tex);
    }

    private static final Map<JsonObject, Design> READY = new IdentityHashMap<>();

    // ------------------------------------------------------------------ their pictures

    /** The pictures of one wing: one, or all of a moving one. They're painted beside the game, so nobody walking up makes it stutter. */
    private static final class Painted {
        final Paint k;
        final Identifier[] tex;
        final int number = made++;
        int have;
        boolean broken;
        long used;
        CompletableFuture<NativeImage[]> next;

        Painted(Paint k, boolean moves) { this.k = k; tex = new Identifier[moves ? k.frames() : 1]; }

        /** The picture for now. Null until the first one is there; it stands still until they all are. */
        Identifier now() {
            used = System.currentTimeMillis();
            int all = tex.length;
            if (have == all) return tex[all == 1 ? 0 : (int) (used % k.anim.ms * all / k.anim.ms)];
            if (broken) return tex[0];
            if (next == null) { if (k.own == null || k.own.here()) { int i = have; next = CompletableFuture.supplyAsync(() -> paint(k, i, all)); } }
            else if (next.isDone()) {
                NativeImage[] made = done(next);
                next = null;
                if (made == null) broken = true;   // it stays as far as it got, instead of failing on every frame
                else { tex[have] = Gfx.smooth("wings_" + number + "_" + have, made); have++; }
            }
            return tex[0];
        }

        void release() {
            for (int i = 0; i < have; i++) Gfx.release(tex[i]);
            if (next != null) next.thenAccept(s -> { for (NativeImage n : s) n.close(); });
        }
    }

    private static final Map<Paint, Painted> PAINTED = new HashMap<>();
    private static int made;
    private static boolean moving = true;

    private static Identifier texture(Paint k) {
        if (moving != Prefs.Performance.MOVING_CAPES.on()) {
            moving = !moving;
            forget(Long.MAX_VALUE);
        }
        Painted p = PAINTED.get(k);
        if (p == null) {
            forget(System.currentTimeMillis() - 120_000);   // nobody with them near you for a while
            PAINTED.put(k, p = new Painted(k, moving && k.moves()));
        }
        return p.now();
    }

    private static void forget(long before) {
        PAINTED.values().removeIf(p -> {
            if (p.used >= before) return false;
            p.release();
            return true;
        });
    }

    private static NativeImage[] done(CompletableFuture<NativeImage[]> job) {
        try {
            return job.join();
        } catch (RuntimeException e) {
            vantage.Vantage.LOG.warn("Couldn't paint wings", e);
            return null;
        }
    }

    /** The wings being made: their paint and which part of the round. */
    private record Try(Paint paint, int part, int all) {}

    private static Try trying, next;
    private static CompletableFuture<NativeImage[]> soon;
    private static final String TRYING = "wings_trying";

    /** Wings that may still be changing: one picture that's painted again, so trying things keeps nothing. */
    public static Worn trying(JsonObject item) {
        Design d = Design.of(item);
        Paint k = d.paint;
        if (soon != null && soon.isDone()) {
            NativeImage[] made = done(soon);
            if (made != null) Gfx.smooth(TRYING, made);
            if (made != null || trying != null) trying = next;
            soon = null;
        }
        int all = k.moves() ? k.anim.rainbow || !k.anim.effects.isEmpty() ? k.parts() * Math.max(1, Math.max(24, k.anim.ms / 40) / k.parts()) : k.parts() : 1;
        Try want = new Try(k, all == 1 ? 0 : (int) (System.currentTimeMillis() % k.anim.ms * all / k.anim.ms), all);
        if (soon == null && (k.own == null || k.own.here()) && !want.equals(trying) && (trying != null || !want.equals(next))) { next = want; soon = CompletableFuture.supplyAsync(() -> paint(k, want.part, all)); }
        return trying == null ? null : new Worn(d, vantage.compat.Mc.id(TRYING));
    }

    // Only the left wing is painted. The right one is the same, mirrored.

    private static NativeImage[] paint(Paint k, int part, int all) { return Gfx.sizes(WIDE, HIGH, wing(k, part, all)); }

    /** The left wing without what moves over it. in: for each dot, how far it is to the edge, or null when nothing asks. */
    private record Base(int[] px, float[] in) {}

    private record Want(Paint still, int part) {}

    private static final Map<Want, Base> BASES = new java.util.LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Want, Base> e) { return size() > 12; }
    };

    private static Base base(Paint k, int part) {
        Want w = new Want(new Paint(k.look, k.hue, k.sat, k.lit, k.own), part);
        synchronized (BASES) { Base b = BASES.get(w); if (b != null) return b; }
        int[] all = colors(k, part), px = new int[WIDE * HIGH];
        for (int y = 0; y < HIGH; y++) System.arraycopy(all, (TOP + y) * W + LEFT, px, y * WIDE, WIDE);
        Base b = new Base(px, inside(px));
        synchronized (BASES) { BASES.put(w, b); }
        return b;
    }

    /** How far every dot is from the nearest see-through one, in dots: once from the top left, once back. */
    private static float[] inside(int[] px) {
        float[] in = new float[px.length];
        for (int way = 1; way >= -1; way -= 2) for (int n = 0; n < px.length; n++) {
            int i = way > 0 ? n : px.length - 1 - n, x = i % WIDE, y = i / WIDE;
            if (px[i] >>> 24 < 128) continue;
            float d = way > 0 ? 9999 : in[i];
            int bx = x - way, by = y - way;
            boolean a = bx >= 0 && bx < WIDE, b = by >= 0 && by < HIGH, c = x + way >= 0 && x + way < WIDE;
            d = Math.min(d, (a ? in[i - way] : 0) + 1);
            d = Math.min(d, (b ? in[i - way * WIDE] : 0) + 1);
            if (a && b) d = Math.min(d, in[i - way * WIDE - way] + 1.414f);
            if (b && c) d = Math.min(d, in[i - way * WIDE + way] + 1.414f);
            in[i] = d;
        }
        return in;
    }

    /** The left wing, part of all the parts of its round. */
    static int[] wing(Paint k, int part, int all) {
        Base b = base(k, part * k.parts() / all);
        int[] px = b.px.clone();
        float t = part / (float) all, unit = HIGH / 16f;
        if (k.anim.rainbow && part > 0) recolor(px, new Paint(k.look, Math.round(360 * t), 100, 100, null));
        if (!k.anim.effects.isEmpty()) {
            CapeEffects.Over over = new CapeEffects.Over(k.anim.effects, t, 0, 0xFFFFFFFF, WIDE / unit);
            int[] from = over.pushes() ? px.clone() : px;
            for (int y = 0; y < HIGH; y++) {
                float v = (y + 0.5f) / unit;
                int push = from == px ? 0 : Math.round(over.push(v) * unit);
                for (int x = 0; x < WIDE; x++) {
                    int i = y * WIDE + x, c = px[i], a = c >>> 24;
                    if (a == 0) continue;
                    if (push != 0 && x - push >= 0 && x - push < WIDE && from[i - push] >>> 24 > 127) c = from[i - push];   // the picture moves, its shape stays
                    float way = (float) (Math.atan2(y - HIGH * 0.45, x - WIDE * 0.55) / (2 * Math.PI) + 0.5) * 52;
                    px[i] = over.over(c | 0xFF000000, (x + 0.5f) / unit, v, b.in[i] / unit, way) & 0xFFFFFF | a << 24;
                }
            }
        }
        spread(px);
        return px;
    }

    /** The picture's dots in the changed colours. */
    public static int[] colors(Paint k) { return colors(k, 0); }

    /** The same for one part of a GIF. */
    private static int[] colors(Paint k, int part) {
        int[] px = look(k.look);
        if (k.own != null) px = k.own.paint(px, part);
        if (k.hue != 0 || k.sat != 100 || k.lit != 100) recolor(px, k);
        return px;
    }

    private static void recolor(int[] px, Paint k) {
        int was = 0, is = recolor(0, k);
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            if (c >>> 24 == 0) continue;
            if ((c & 0xFFFFFF) != was) { was = c & 0xFFFFFF; is = recolor(was, k); }
            px[i] = c & 0xFF000000 | is;
        }
    }

    /** Both wings as a PNG. */
    public static byte[] file(Paint k) {
        int[] px = colors(k);
        for (int i = 0; i < px.length; i++) if (px[i] >>> 24 == 0) px[i] = 0;
        return Png.write(px, W, H);
    }

    /** One of our own pictures. */
    static int[] look(String look) {
        int[] px = new int[W * H];
        try (InputStream in = Wings.class.getResourceAsStream("/assets/vantage/textures/wings/" + look + ".png"); NativeImage img = NativeImage.read(in)) {
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) px[y * W + x] = img.getPixel(x, y);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return px;
    }

    /** One colour, turned round the colour wheel and made stronger or lighter. */
    static int recolor(int rgb, Paint k) {
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        double a = Math.toRadians(k.hue), cos = Math.cos(a), sin = Math.sin(a);
        double third = (1 - cos) / 3, root = Math.sqrt(1 / 3.0) * sin;
        double nr = r * (cos + third) + g * (third - root) + b * (third + root), ng = r * (third + root) + g * (cos + third) + b * (third - root), nb = r * (third - root) + g * (third + root) + b * (cos + third);
        double grey = 0.299 * nr + 0.587 * ng + 0.114 * nb, s = k.sat / 100.0, l = k.lit / 100.0;
        return byteOf((grey + (nr - grey) * s) * l) << 16 | byteOf((grey + (ng - grey) * s) * l) << 8 | byteOf((grey + (nb - grey) * s) * l);
    }

    private static int byteOf(double v) { return (int) Math.round(Math.max(0, Math.min(1, v)) * 255); }

    /** Gives see-through dots beside the wings their colour, so smooth edges don't turn dark. */
    private static void spread(int[] px) {
        for (int round = 0; round < 2; round++) {
            int[] was = px.clone();
            for (int y = 1; y < HIGH - 1; y++) for (int x = 1; x < WIDE - 1; x++) {
                int i = y * WIDE + x;
                if (was[i] >>> 24 != 0 || round == 1 && (was[i] & 0xFFFFFF) != 0) continue;
                for (int n : new int[]{i - 1, i + 1, i - WIDE, i + WIDE})
                    if (was[n] >>> 24 != 0 || round == 1 && (was[n] & 0xFFFFFF) != 0) { px[i] = was[n] & 0xFFFFFF; break; }
            }
        }
    }
}
