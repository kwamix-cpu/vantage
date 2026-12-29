package vantage.badge;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import vantage.compat.Gfx;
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
    public record Paint(String look, int hue, int sat, int lit, WingsPhoto own) {}

    /** How wings look and flap. 100 is normal; sweep in degrees, up in 16ths of a block. flat: 100 lies back from the shoulders, 0 hangs down the back. */
    public record Design(Paint paint, int speed, int flap, int fold, int size, int sweep, int up, int flat, boolean glow) {
        public static final Design PLAIN = of(null);

        public static Design of(JsonObject item) {
            JsonObject w = item != null && item.get("w") instanceof JsonObject o ? o : new JsonObject();
            String look = Live.str(w, "look");
            return new Design(new Paint(LOOKS.contains(look) ? look : LOOKS.get(0), Math.floorMod(n(w, "hue", 0, 0, 360), 360), n(w, "sat", 100, 0, 200), n(w, "lit", 100, 30, 170), WingsPhoto.of(w)),
                    n(w, "speed", 100, 0, 300), n(w, "flap", 100, 0, 200), n(w, "fold", 100, 0, 200), n(w, "size", 100, 50, 200), n(w, "sweep", 10, 0, 70), n(w, "up", 0, -4, 4), n(w, "flat", 100, 0, 100), Live.bool(w, "glow"));
        }

        static int n(JsonObject o, String k, int def, int least, int most) { return o.has(k) ? (int) Math.max(least, Math.min(most, Live.num(o, k))) : def; }

        // Like a dragon's: up slowly with the tips bent up, down with them stretched out. 40 ticks, 2 seconds, for a whole one.
        /** Whether the front bone sticks out: a picture of whole wings has its own bone somewhere else. */
        public boolean bone() { return paint.own == null || paint.own.bones() || paint.own.ours(); }

        private double turn(float t) { return t * Math.PI / 20 * speed / 100; }

        /** How far up the wings are, in degrees. t: the game's ticks. */
        public float flapAt(float t) { return 9 + 47 * flap / 100f * (float) Math.sin(turn(t)); }

        /** How far the tips are bent up, in degrees. */
        public float foldAt(float t) { return fold / 100f * (19 + 43 * (float) Math.cos(turn(t) + 0.26)); }

        /** How far the back edge is up, in degrees: most on the way up. */
        public float tiltAt(float t) { return 8 + 12 * Math.min(100, flap) / 100f * (float) Math.cos(turn(t)); }
    }

    /** Wings with their picture, ready to draw. */
    public record Worn(Design design, Identifier tex) {}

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

    private static final class Painted {
        CompletableFuture<NativeImage[]> job;
        Identifier tex;
        long used;
    }

    private static final Map<Paint, Painted> PAINTED = new HashMap<>();
    private static int made;

    /** Painted beside the game, once. Null until it's there. */
    private static Identifier texture(Paint k) {
        long now = System.currentTimeMillis();
        Painted p = PAINTED.get(k);
        if (p == null) {
            if (k.own != null && !k.own.here()) return null;   // its picture is on its way
            PAINTED.values().removeIf(x -> {   // nobody with them near you for a while
                if (x.job != null || x.used > now - 120_000) return false;
                if (x.tex != null) Gfx.release(x.tex);
                return true;
            });
            PAINTED.put(k, p = new Painted());
            p.job = CompletableFuture.supplyAsync(() -> paint(k));
        }
        p.used = now;
        if (p.job != null && p.job.isDone()) {
            NativeImage[] done = done(p.job);
            p.job = null;
            if (done != null) p.tex = Gfx.smooth("wings_" + made++, done);
        }
        return p.tex;
    }

    private static NativeImage[] done(CompletableFuture<NativeImage[]> job) {
        try {
            return job.join();
        } catch (RuntimeException e) {
            vantage.Vantage.LOG.warn("Couldn't paint wings", e);
            return null;
        }
    }

    private static Paint trying, next;
    private static CompletableFuture<NativeImage[]> soon;
    private static final String TRYING = "wings_trying";

    /** Wings that may still be changing: one picture that's painted again, so trying colours keeps nothing. */
    public static Worn trying(JsonObject item) {
        Design d = Design.of(item);
        if (soon != null && soon.isDone()) {
            NativeImage[] made = done(soon);
            if (made != null) Gfx.smooth(TRYING, made);
            if (made != null || trying != null) trying = next;
            soon = null;
        }
        if (soon == null && (d.paint.own == null || d.paint.own.here()) && !d.paint.equals(trying) && (trying != null || !d.paint.equals(next))) { next = d.paint; soon = CompletableFuture.supplyAsync(() -> paint(d.paint)); }
        return trying == null ? null : new Worn(d, vantage.compat.Mc.id(TRYING));
    }

    private static NativeImage[] paint(Paint k) { return Gfx.sizes(W, H, colors(k)); }

    /** The picture's dots in the changed colours. */
    public static int[] colors(Paint k) {
        int[] px = look(k.look);
        if (k.own != null) px = k.own.paint(px);
        if (k.hue != 0 || k.sat != 100 || k.lit != 100) {
            int was = 0, is = 0;
            for (int i = 0; i < px.length; i++) {
                int c = px[i];
                if (c >>> 24 == 0) continue;
                if ((c & 0xFFFFFF) != was || i == 0) { was = c & 0xFFFFFF; is = recolor(was, k); }
                px[i] = c & 0xFF000000 | is;
            }
        }
        spread(px);
        return px;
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
            for (int y = 1; y < H - 1; y++) for (int x = 1; x < W - 1; x++) {
                int i = y * W + x;
                if (was[i] >>> 24 != 0 || round == 1 && (was[i] & 0xFFFFFF) != 0) continue;
                for (int n : new int[]{i - 1, i + 1, i - W, i + W})
                    if (was[n] >>> 24 != 0 || round == 1 && (was[n] & 0xFFFFFF) != 0) { px[i] = was[n] & 0xFFFFFF; break; }
            }
        }
    }
}
