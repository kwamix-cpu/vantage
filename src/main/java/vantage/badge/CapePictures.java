package vantage.badge;

import com.google.gson.JsonObject;
import org.lwjgl.PointerBuffer;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import vantage.Vantage;
import vantage.config.Settings;
import vantage.remote.Hub;
import vantage.remote.Live;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The pictures on capes (1.3.16). The owner's file is made small enough to send and kept as a PNG named after what's in it; the check-in
 * server hands it to players who see the cape, and each keeps it on disk, so it's only sent once.
 */
public final class CapePictures {
    private CapePictures() {}

    /** A picture, ARGB. The parts of a moving one are under each other. */
    public record Pic(String id, int w, int h, int[] px) {}

    /** What came out of a file. ms: how long a moving one takes. file: it's a cape file for the game. */
    public record Taken(Pic pic, int frames, int ms, boolean file) {}

    /** The biggest file that's read, and how big it may be once it's made small. */
    private static final int MOST_READ = 24 << 20, MOST_STILL = 1_100_000, MOST_MOVING = 1_200_000;
    public static final int MOST_FRAMES = 24;

    private static final Map<String, Pic> HAVE = new ConcurrentHashMap<>();
    private static final Set<String> ASKED = ConcurrentHashMap.newKeySet();
    private static final Map<String, Long> AGAIN = new ConcurrentHashMap<>();   // when one that couldn't be had may be asked for again
    private static final Map<String, Integer> MISSED = new ConcurrentHashMap<>();   // how often it couldn't be had
    private static final Map<String, byte[]> MINE = new ConcurrentHashMap<>();   // put on a cape here, so the server may not have them yet

    public static void put(Pic p) { HAVE.put(p.id, p); }

    /** The picture, or null while it isn't here yet (it's on its way then). Any thread. */
    public static Pic get(String id) {
        Pic p = HAVE.get(id);
        if (p != null || !id.matches("[0-9a-f]{24}")) return p;
        Long again = AGAIN.get(id);
        if (again != null && System.currentTimeMillis() < again || !ASKED.add(id)) return null;
        vantage.data.Io.run(() -> {
            try {
                if (Files.exists(file(id)) && keep(id, Files.readAllBytes(file(id)))) { ASKED.remove(id); return; }
            } catch (Exception e) {
                Vantage.LOG.debug("couldn't read a cape's picture", e);
            }
            JsonObject a = new JsonObject();
            a.addProperty("pic", id);
            Hub.call("/live", null, a, r -> vantage.data.Io.run(() -> {
                boolean ok = false;
                try {
                    byte[] png = Base64.getDecoder().decode(Live.str(r, "pic"));
                    ok = keep(id, png);
                    if (ok) store(id, png);
                } catch (Exception e) {
                    Vantage.LOG.debug("couldn't get a cape's picture", e);
                } finally {
                    if (!ok) AGAIN.put(id, System.currentTimeMillis() + Math.min(300, 15L << 2 * Math.min(3, MISSED.merge(id, 1, Integer::sum) - 1)) * 1000);   // 15 s, 1 min, 4 min, then 5
                    ASKED.remove(id);
                }
            }));
        });
        return null;
    }

    private static Path file(String id) { return Settings.dir().resolve("capes").resolve(id + ".png"); }

    private static void store(String id, byte[] png) throws java.io.IOException {
        Files.createDirectories(file(id).getParent());
        Files.write(file(id), png);
    }

    /** Takes a finished PNG in, when it really is the one with this name. */
    private static boolean keep(String id, byte[] png) throws Exception {
        if (png.length == 0 || !id(png).equals(id)) return false;
        int[][] size = new int[1][];
        int[] px = read(png, size);
        put(new Pic(id, size[0][0], size[0][1], px));
        return true;
    }

    private static String id(byte[] png) throws Exception { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(png)).substring(0, 24); }

    /** What has to go along when a cape with this picture is saved: the picture itself, or null when it was on the cape already. */
    public static String toSend(String id) { byte[] b = MINE.get(id); return b == null ? null : Base64.getEncoder().encodeToString(b); }

    // ------------------------------------------------------------------ from a file

    /** Reads a picture file and makes it ready for a cape. Throws with words for the person when it can't. Not on the game's thread. */
    public static Taken take(Path from) throws Exception {
        if (!Files.isRegularFile(from)) throw new IllegalArgumentException("That isn't a picture file.");
        if (Files.size(from) > MOST_READ) throw new IllegalArgumentException("That file is too big. Use one under 24 MB.");
        return take(Files.readAllBytes(from));
    }

    /** Reads a picture or a GIF for wings, kept as sharp as it can be sent. */
    public static Taken takeWings(Path from) throws Exception {
        if (!Files.isRegularFile(from)) throw new IllegalArgumentException("That isn't a picture file.");
        if (Files.size(from) > MOST_READ) throw new IllegalArgumentException("That file is too big. Use one under 24 MB.");
        return takeWings(Files.readAllBytes(from));
    }

    static Taken takeWings(byte[] data) throws Exception {
        int parts = gifFrames(data);
        if (parts > 1) {
            Gif g = gif(data, parts);
            int k = blocks(g.px, g.w, g.h, g.frames), w = g.w / k, one = g.h / k;
            int[] px = k == 1 ? g.px : own(g.px, g.w, k, w, one * g.frames);
            return finish(px, w, one * g.frames, g.frames, g.ms, false, Math.min(1, 1024f / Math.max(w, one)));
        }
        int[][] size = new int[1][];
        int[] px = read(data, size);
        int w = size[0][0], h = size[0][1];
        return finish(px, w, h, 1, 0, false, Math.min(1, 1024f / Math.max(w, h)));
    }

    static Taken take(byte[] data) throws Exception {
        int w, h, frames = 1, ms = 0;
        int[] px;
        int parts = gifFrames(data);
        if (parts > 1) {
            Gif g = gif(data, parts);
            w = g.w;
            h = g.h * g.frames;
            px = g.px;
            frames = g.frames;
            ms = g.ms;
        } else {
            int[][] size = new int[1][];
            px = read(data, size);
            w = size[0][0];
            h = size[0][1];
        }
        boolean file = false;
        if (parts <= 1) {
            int strip = Math.round(h * 2f / w);
            if (strip >= 1 && strip <= 64 && Math.abs(h * 2f / w - strip) <= 0.02f * strip) {   // the whole layout, in any size: it may be a saved preview
                boolean game = w == 64 && h == 32 * strip;   // nothing else has this size
                if (capeFile(px, w, h / strip, game)) {
                    frames = strip;
                    h = h / strip * strip;
                    px = tidy(Arrays.copyOf(px, w * h), w, h / strip, strip);
                    file = true;
                }
            }
            for (int[] one : new int[][]{{46, 22}, {22, 17}}) {   // only the part that's used
                if (file || w % one[0] != 0 || h % (w / one[0] * one[1]) != 0) continue;
                int s = w / one[0], n = h / (one[1] * s);
                if (n > 64) continue;
                int[] whole = lay(px, w, one[1] * s, n, s);
                if (!capeFile(whole, 64 * s, 32 * s, s == 1)) continue;
                px = whole;
                w = 64 * s;
                h = 32 * s * n;
                frames = n;
                file = true;
            }
        }
        if (frames > MOST_FRAMES) { px = fewer(px, w, h / frames, frames); h = h / frames * MOST_FRAMES; frames = MOST_FRAMES; }
        if (frames > 1 && !file) {   // pixel art that was made bigger: back to its own dots, so they stay sharp
            int k = blocks(px, w, h / frames, frames);
            if (k > 1) {
                px = own(px, w, k, w / k, h / k);
                w /= k;
                h /= k;
            }
        }
        if (file && ms == 0 && frames > 1) ms = Math.max(1000, frames * 100);
        int one = h / frames, most = file ? frames > 1 ? 1024 : 2048 : 1600;
        // a moving one keeps a bit more than the cape shows when it's covered; whatever sticks out at the sides doesn't cost it that
        float small = frames > 1 && !file ? Math.min(1, Math.min(1024f / w, 1.2f * Math.max(10f * CapeArt.S / w, 16f * CapeArt.S / one))) : file ? Math.min(1, most / (float) Math.max(w, one))
                : Math.min(1, Math.min(most / (float) Math.max(w, one), 1.5f * Math.max(10f * CapeArt.S_PICTURE / w, 16f * CapeArt.S_PICTURE / one)));   // still sharp when it's made bigger on the cape
        return finish(px, w, h, frames, ms, file, small);
    }

    /** Makes it small enough to send, and keeps it. small: how much smaller to start with. */
    private static Taken finish(int[] px, int w, int h, int frames, int ms, boolean file, float small) throws Exception {
        int one = h / frames;
        byte[] png;
        int nw, nh;
        int[] now;
        while (true) {   // smaller until it's quick to send
            nw = Math.max(1, Math.round(w * small));
            nh = Math.max(1, Math.round(one * small));
            now = nw == w && nh == one ? px : new int[nw * nh * frames];
            if (now != px) for (int i = 0; i < frames; i++) System.arraycopy(shrink(Arrays.copyOfRange(px, i * w * one, (i + 1) * w * one), w, one, nw, nh), 0, now, i * nw * nh, nw * nh);
            boolean hopeless = frames > 1 && now.length * 3L > MOST_MOVING * 8L;   // every colour never fits, so don't spend seconds trying
            png = hopeless ? null : Png.write(now, nw, nh * frames);
            if (frames > 1 && (hopeless || png.length > MOST_MOVING)) {   // 256 colours, like a GIF has, look far better than fewer dots
                int[] all = now;
                for (int mix : new int[]{20, 0}) {
                    now = Colors.fewer(all, nw, mix);
                    png = Png.write(now, nw, nh * frames);
                    if (png.length <= MOST_MOVING) break;
                }
            }
            if (png.length <= (frames > 1 ? MOST_MOVING : MOST_STILL) || small < 0.02f) break;
            small *= 0.85f;
        }
        Pic p = new Pic(id(png), nw, nh * frames, now);
        put(p);
        MINE.put(p.id, png);
        try { store(p.id, png); } catch (java.io.IOException | RuntimeException e) { Vantage.LOG.debug("couldn't keep a cape's picture", e); }
        return new Taken(p, frames, ms, file);
    }

    /** Pixel art that was made k times bigger, back in its own dots: nw x nh of them. */
    private static int[] own(int[] px, int w, int k, int nw, int nh) {
        int[] out = new int[nw * nh];
        for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) out[y * nw + x] = px[y * k * w + x * k];
        return out;
    }

    /** How many times bigger than its own dots pixel art was made: every square of that size is one colour. 1 for anything else. */
    static int blocks(int[] px, int w, int one, int n) {
        for (int k = Math.min(w, one) / 8; k > 1; k--) {
            if (w % k != 0 || one % k != 0) continue;
            boolean all = true;
            for (int i = 0; i < px.length && all; i++) { int x = i % w, y = i / w; all = px[i] == px[(y - y % k) * w + x - x % k]; }
            if (all) return k;
        }
        return 1;
    }

    /** Puts small cape files (only the used part) in the full layout. */
    private static int[] lay(int[] px, int w, int one, int n, int s) {
        int[] out = new int[64 * s * 32 * s * n];
        for (int i = 0; i < n; i++) for (int y = 0; y < one; y++) System.arraycopy(px, (i * one + y) * w, out, (i * 32 * s + y) * 64 * s, w);
        return out;
    }

    /**
     * Whether it's laid out like the game's own capes: something on the back, and nothing where the game has nothing. That part may be
     * see-through or all one colour. game: it has the size only capes have, so only an empty back rules it out.
     */
    private static boolean capeFile(int[] px, int w, int h, boolean game) {
        int back = 0, filled = 0, empty = 0, rest = 0, corner = px[w * h - 1];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float cx = (x + 0.5f) * 64 / w, cy = (y + 0.5f) * 32 / h;
            int c = px[y * w + x];
            boolean nothing = nothing(c, corner);
            if (cx >= 1 && cx < 11 && cy >= 1 && cy < 17) { back++; if (game ? c >>> 24 > 127 : !nothing) filled++; }
            else if (cx >= 47 || cy >= 23) { rest++; if (nothing) empty++; }   // a little room, for a preview that was made bigger or smaller
        }
        return filled > back * (game ? 0 : 0.1) && (game || empty > rest * 0.95);
    }

    private static boolean nothing(int c, int corner) { return c >>> 24 < 16 || corner >>> 24 > 127 && c >>> 24 > 127 && far(c, corner) < 12; }

    /** A cape file with a background instead of see-through parts: takes that out around the elytra, or it would be a part of the wings. */
    private static int[] tidy(int[] px, int w, int one, int n) {
        for (int i = 0; i < n; i++) {
            int at = i * w * one, corner = px[at + w * one - 1], all = 0, same = 0;
            if (corner >>> 24 < 128) continue;
            for (int y = 0; y < one * 22 / 32; y++) for (int x = w * 22 / 64; x < w * 46 / 64; x++) { all++; if (nothing(px[at + y * w + x], corner)) same++; }
            boolean none = same > all * 0.95;
            for (int y = 0; y < one * 22 / 32; y++) for (int x = w * 22 / 64; x < w * 46 / 64; x++) {
                int j = at + y * w + x;
                if (nothing(px[j], corner) && (none || !CapeArt.wing((x + 0.5f) * 64 / w, (y + 0.5f) * 32 / one))) px[j] = 0;
            }
        }
        return px;
    }

    private static int[] fewer(int[] px, int w, int one, int n) {
        int[] out = new int[w * one * MOST_FRAMES];
        for (int i = 0; i < MOST_FRAMES; i++) System.arraycopy(px, i * n / MOST_FRAMES * w * one, out, i * w * one, w * one);
        return out;
    }

    /** Smaller, with every new dot the average of all it covers. */
    static int[] shrink(int[] px, int w, int h, int nw, int nh) {
        int[] out = new int[nw * nh];
        for (int y = 0; y < nh; y++) for (int x = 0; x < nw; x++) {
            double x1 = (double) x * w / nw, x2 = (double) (x + 1) * w / nw, y1 = (double) y * h / nh, y2 = (double) (y + 1) * h / nh, a = 0, r = 0, g = 0, b = 0, all = 0;
            for (int j = (int) y1; j < Math.min(h, Math.ceil(y2 - 1e-9)); j++) for (int i = (int) x1; i < Math.min(w, Math.ceil(x2 - 1e-9)); i++) {
                double part = (Math.min(i + 1, x2) - Math.max(i, x1)) * (Math.min(j + 1, y2) - Math.max(j, y1));
                int c = px[j * w + i];
                double see = part * (c >>> 24);
                all += part;
                a += see;
                r += see * (c >> 16 & 255);
                g += see * (c >> 8 & 255);
                b += see * (c & 255);
            }
            out[y * nw + x] = a <= 0 ? 0 : (int) Math.round(a / all) << 24 | (int) Math.round(r / a) << 16 | (int) Math.round(g / a) << 8 | (int) Math.round(b / a);
        }
        return out;
    }

    private static final String CANT = "That picture can't be read. Use a PNG, JPG or GIF.";

    private static int[] read(byte[] data, int[][] size) {
        ByteBuffer in = MemoryUtil.memAlloc(data.length);
        try (MemoryStack st = MemoryStack.stackPush()) {
            in.put(data).flip();
            IntBuffer w = st.mallocInt(1), h = st.mallocInt(1), n = st.mallocInt(1);
            if (!STBImage.stbi_info_from_memory(in, w, h, n)) throw new IllegalArgumentException(CANT);
            if ((long) w.get(0) * h.get(0) > 50_000_000L) throw new IllegalArgumentException("That picture is too big. Use a smaller one.");
            ByteBuffer out = STBImage.stbi_load_from_memory(in, w, h, n, 4);
            if (out == null) throw new IllegalArgumentException(CANT);
            try {
                size[0] = new int[]{w.get(0), h.get(0)};
                return argb(out, w.get(0) * h.get(0), 0);
            } finally {
                STBImage.stbi_image_free(out);
            }
        } finally {
            MemoryUtil.memFree(in);
        }
    }

    private static int[] argb(ByteBuffer b, int n, int from) {
        int[] px = new int[n];
        for (int i = 0; i < n; i++) {
            int j = from + i * 4;
            px[i] = (b.get(j + 3) & 255) << 24 | (b.get(j) & 255) << 16 | (b.get(j + 1) & 255) << 8 | b.get(j + 2) & 255;
        }
        return px;
    }

    private record Gif(int w, int h, int frames, int ms, int[] px) {}

    private static Gif gif(byte[] data, int parts) {
        int gw = data[6] & 255 | (data[7] & 255) << 8, gh = data[8] & 255 | (data[9] & 255) << 8;
        if ((long) gw * gh * parts * 4 > 600_000_000L) throw new IllegalArgumentException("That GIF is too big. Use a smaller or shorter one.");
        ByteBuffer in = MemoryUtil.memAlloc(data.length);
        PointerBuffer times = MemoryUtil.memCallocPointer(1);
        try (MemoryStack st = MemoryStack.stackPush()) {
            in.put(data).flip();
            IntBuffer w = st.mallocInt(1), h = st.mallocInt(1), z = st.mallocInt(1), n = st.mallocInt(1);
            ByteBuffer out = STBImage.stbi_load_gif_from_memory(in, times, w, h, z, n, 4);
            if (out == null) throw new IllegalArgumentException(CANT);
            try {
                int count = z.get(0), one = w.get(0) * h.get(0), total = 0;
                IntBuffer each = times.get(0) == 0 ? null : MemoryUtil.memIntBuffer(times.get(0), count);
                int[] until = new int[count];
                for (int i = 0; i < count; i++) { int t = each == null ? 100 : each.get(i); until[i] = total += t < 20 ? 100 : t; }   // like browsers do
                int keep = Math.min(MOST_FRAMES, count);
                int[] px = new int[one * keep];
                for (int i = 0, at = 0; i < keep; i++) {
                    long when = (long) total * i / keep;
                    if (count <= MOST_FRAMES && total == count * (until[0])) at = i;
                    else while (at < count - 1 && until[at] <= when) at++;
                    System.arraycopy(argb(MemoryUtil.memByteBuffer(MemoryUtil.memAddress(out) + (long) at * one * 4, one * 4), one, 0), 0, px, i * one, one);
                }
                return new Gif(w.get(0), h.get(0), keep, total, px);
            } finally {
                STBImage.stbi_image_free(out);
            }
        } finally {
            if (times.get(0) != 0) STBImage.nstbi_image_free(times.get(0));
            MemoryUtil.memFree(times);
            MemoryUtil.memFree(in);
        }
    }

    /** How many pictures a GIF has; 0 when it isn't one. */
    static int gifFrames(byte[] d) {
        if (d.length < 14 || d[0] != 'G' || d[1] != 'I' || d[2] != 'F') return 0;
        int i = 13 + ((d[10] & 128) != 0 ? 3 << (d[10] & 7) + 1 : 0), n = 0;
        try {
            while (i < d.length) {
                int kind = d[i++] & 255;
                if (kind == 0x2C) { n++; int f = d[i + 8]; i += 9 + ((f & 128) != 0 ? 3 << (f & 7) + 1 : 0) + 1; }
                else if (kind == 0x21) i++;
                else break;
                while (d[i] != 0) i += (d[i] & 255) + 1;
                i++;
            }
        } catch (ArrayIndexOutOfBoundsException cut) {
            return n;   // the file stops early; what's there still counts
        }
        return n;
    }

    // ------------------------------------------------------------------ ready to paint with

    private record Want(String id, int frames, int cut, float sharp, boolean file) {}

    private static final Map<Want, Ready> READY = new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Want, Ready> e) { return size() > 12; }
    };

    /** The picture in smaller and smaller sizes, so it stays smooth however small it's shown. */
    static Ready ready(String id, int frames, int cut, float sharp, boolean file) {
        Pic p = get(id);
        if (p == null || p.h < frames) return null;
        Want k = new Want(id, frames, cut, sharp, file);
        synchronized (READY) {
            Ready r = READY.get(k);
            if (r == null) READY.put(k, r = new Ready(p, frames, cut, sharp, file));
            return r;
        }
    }

    static final class Ready {
        private final int[][][] px;   // for each part, its sizes
        private final int[] ws, hs;
        private final boolean wings;

        Ready(Pic p, int frames, int cut, float sharp, boolean file) {
            int w = p.w, h = p.h / frames, sizes = 1;
            while (Math.min(w, h) >> sizes > 0 && sizes < 8) sizes++;
            ws = new int[sizes];
            hs = new int[sizes];
            for (int i = 0; i < sizes; i++) { ws[i] = Math.max(1, w >> i); hs[i] = Math.max(1, h >> i); }
            px = new int[frames][sizes][];
            for (int f = 0; f < frames; f++) {
                int[] one = Arrays.copyOfRange(p.px, f * w * h, (f + 1) * w * h);
                if (cut > 0) cut(one, w, h, cut);
                if (file) margins(one, w, h);
                if (sharp != 1) one = sharpen(one, w, h, sharp);
                for (int i = 0; i < sizes; i++) px[f][i] = one = i == 0 ? one : shrink(one, ws[i - 1], hs[i - 1], ws[i], hs[i]);
            }
            int filled = 0;
            for (int y = h * 2 / 32; y < h * 22 / 32; y++) for (int x = w * 36 / 64; x < w * 46 / 64; x++) if (px[0][0][y * w + x] >>> 24 > 127) filled++;
            wings = filled > w * 10 / 64 * (h * 20 / 32) / 3;
        }

        /** The sides around the back of a cape file get the colours of its edge, or a black line in them would shine through where they meet. */
        private static void margins(int[] p, int w, int h) {
            int x1 = (w + 63) / 64, x2 = w * 11 / 64, x3 = (w * 12 + 63) / 64, y1 = (h + 31) / 32, y2 = h * 17 / 32, to = w * 22 / 64;
            for (int y = y1; y < y2; y++) for (int x = 0; x < x3; x++)
                if (x < x1) p[y * w + x] = p[y * w + x1];
                else if (x >= x2) p[y * w + x] = p[y * w + (x < (x2 + x3 + 1) / 2 ? x2 - 1 : x3)];
            for (int x = 0; x < to; x++) {
                for (int y = 0; y < y1; y++) p[y * w + x] = p[y1 * w + x];
                for (int y = y2; y < Math.min(h, y2 + y1); y++) p[y * w + x] = p[(y2 - 1) * w + x];
            }
        }

        /** Whether a cape file has an elytra in it. */
        boolean wings() { return wings; }

        /** The colour at u, v (0 to 1). dots: how wide the whole picture is shown. */
        int at(int frame, float u, float v, float dots, boolean crisp, boolean again) {
            float much = ws[0] / Math.max(1, dots);
            int i = much <= 1 ? 0 : Math.min(ws.length - 1, (int) (Math.log(much) / Math.log(2)));   // never the size below what's shown: that would be blurry
            int w = ws[i], h = hs[i];
            int[] p = px[frame][i];
            if (crisp && i == 0) return p[Math.max(0, Math.min(h - 1, (int) (v * h))) * w + Math.max(0, Math.min(w - 1, (int) (u * w)))];
            if (much < 0.8f) return curve(p, w, h, u * w - 0.5f, v * h - 0.5f, again);
            float x = u * w - 0.5f, y = v * h - 0.5f;
            int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
            float fx = x - x0, fy = y - y0;
            int a = p[row(y0, h, again) * w + row(x0, w, again)], b = p[row(y0, h, again) * w + row(x0 + 1, w, again)];
            int c = p[row(y0 + 1, h, again) * w + row(x0, w, again)], d = p[row(y0 + 1, h, again) * w + row(x0 + 1, w, again)];
            if (a == b && b == c && c == d) return a;
            float wa = (1 - fx) * (1 - fy) * (a >>> 24), wb = fx * (1 - fy) * (b >>> 24), wc = (1 - fx) * fy * (c >>> 24), wd = fx * fy * (d >>> 24), see = wa + wb + wc + wd;
            if (see <= 0) return 0;
            float r = wa * (a >> 16 & 255) + wb * (b >> 16 & 255) + wc * (c >> 16 & 255) + wd * (d >> 16 & 255);
            float g = wa * (a >> 8 & 255) + wb * (b >> 8 & 255) + wc * (c >> 8 & 255) + wd * (d >> 8 & 255);
            float l = wa * (a & 255) + wb * (b & 255) + wc * (c & 255) + wd * (d & 255);
            return Math.min(255, Math.round(see)) << 24 | Math.min(255, Math.round(r / see)) << 16 | Math.min(255, Math.round(g / see)) << 8 | Math.min(255, Math.round(l / see));
        }

        /** Shown bigger than it is: a curve through the 4 x 4 dots around it (Catmull-Rom), clearly sharper than straight lines between two. */
        private static int curve(int[] p, int w, int h, float x, float y, boolean again) {
            int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
            float fx = x - x0, fy = y - y0, a = 0, r = 0, g = 0, l = 0;
            for (int j = -1; j < 3; j++) {
                float wy = weight(j - fy);
                int at = row(y0 + j, h, again) * w;
                for (int i = -1; i < 3; i++) {
                    int c = p[at + row(x0 + i, w, again)];
                    float part = wy * weight(i - fx) * (c >>> 24);
                    a += part;
                    r += part * (c >> 16 & 255);
                    g += part * (c >> 8 & 255);
                    l += part * (c & 255);
                }
            }
            return a < 1 ? 0 : byteOf(a) << 24 | byteOf(r / a) << 16 | byteOf(g / a) << 8 | byteOf(l / a);
        }

        private static float weight(float d) {
            d = Math.abs(d);
            return d < 1 ? (1.5f * d - 2.5f) * d * d + 1 : d < 2 ? ((-0.5f * d + 2.5f) * d - 4) * d + 2 : 0;
        }

        private static int row(int i, int n, boolean again) { return again ? Math.floorMod(i, n) : Math.max(0, Math.min(n - 1, i)); }
    }

    private static int byteOf(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    /** Sharper (above 1) or blurrier (below 1) than it is. */
    static int[] sharpen(int[] px, int w, int h, float sharp) {
        int far = sharp > 1 ? Math.max(1, Math.round(h / 400f)) : Math.max(1, Math.round((1 - sharp) * h / 24f));
        int[] soft = blur(blur(px, w, h, far, true), w, h, far, false);
        if (sharp < 1) return blur(blur(soft, w, h, far, true), w, h, far, false);
        int[] out = new int[px.length];
        float much = (sharp - 1) * 1.6f;
        for (int i = 0; i < px.length; i++) {
            int c = px[i], s = soft[i], now = c & 0xFF000000;
            if (c >>> 24 == 0) continue;
            for (int k = 0; k <= 16; k += 8) { int a = c >> k & 255; now |= byteOf(a + (a - (s >> k & 255)) * much) << k; }
            out[i] = now;
        }
        return out;
    }

    private static void count(long[] sum, int c, int way) {
        long see = (long) way * (c >>> 24);
        sum[0] += see;
        sum[1] += see * (c >> 16 & 255);
        sum[2] += see * (c >> 8 & 255);
        sum[3] += see * (c & 255);
    }

    /** Every dot the average of those up to this far beside it (or above and under it), see-through ones left out of the colour. */
    private static int[] blur(int[] px, int w, int h, int far, boolean across) {
        int[] out = new int[px.length];
        int n = across ? w : h, lines = across ? h : w, step = across ? 1 : w, next = across ? w : 1;
        for (int line = 0; line < lines; line++) {
            long[] sum = new long[4];
            for (int i = -far; i < far; i++) count(sum, px[line * next + Math.max(0, Math.min(n - 1, i)) * step], 1);
            for (int i = 0; i < n; i++) {   // a window that slides along: one dot comes in, one goes out
                count(sum, px[line * next + Math.min(n - 1, i + far) * step], 1);
                long a = sum[0];
                out[line * next + i * step] = a <= 0 ? 0 : (int) (a / (2 * far + 1)) << 24 | (int) (sum[1] / a) << 16 | (int) (sum[2] / a) << 8 | (int) (sum[3] / a);
                count(sum, px[line * next + Math.max(0, i - far) * step], -1);
            }
        }
        return out;
    }

    /** Takes out what's behind the thing in the picture: everything like the corners' colour that's joined to the sides. much: 1 to 100. */
    static void cut(int[] px, int w, int h, int much) {
        int[] corners = {px[0], px[w - 1], px[(h - 1) * w], px[h * w - 1]};
        int back = corners[0], best = -1;
        for (int c : corners) { int same = 0; for (int o : corners) if (far(c, o) < 40) same++; if (c >>> 24 > 127 && same > best) { best = same; back = c; } }
        if (back >>> 24 < 128) return;   // nothing's behind it already
        float most = 8 + much * 2.4f;
        boolean[] seen = new boolean[px.length];
        ArrayDeque<Integer> todo = new ArrayDeque<>();
        for (int x = 0; x < w; x++) { todo.add(x); todo.add((h - 1) * w + x); }
        for (int y = 0; y < h; y++) { todo.add(y * w); todo.add(y * w + w - 1); }
        while (!todo.isEmpty()) {
            int i = todo.poll();
            if (seen[i]) continue;
            seen[i] = true;
            int c = px[i];
            float d = c >>> 24 < 16 ? 0 : far(c, back);
            if (d >= most) {   // the rim: the closer to the background, the more see-through
                float in = Math.min(1, (d - most) / (most * 0.8f + 12));
                px[i] = c & 0xFFFFFF | Math.round((c >>> 24) * in) << 24;
                continue;
            }
            px[i] = 0;
            int x = i % w;
            if (x > 0) todo.add(i - 1);
            if (x < w - 1) todo.add(i + 1);
            if (i >= w) todo.add(i - w);
            if (i < px.length - w) todo.add(i + w);
        }
    }

    private static float far(int a, int b) {
        int r = (a >> 16 & 255) - (b >> 16 & 255), g = (a >> 8 & 255) - (b >> 8 & 255), l = (a & 255) - (b & 255);
        return (float) Math.sqrt((2 * r * r + 4 * g * g + 3 * l * l) / 9f);
    }
}
