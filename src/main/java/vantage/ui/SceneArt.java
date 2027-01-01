package vantage.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import vantage.Vantage;
import vantage.compat.Gfx;
import vantage.config.Settings;

import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Pictures for the main menu: a small one of each background, your own background, and soft glows (2.0.1). */
final class SceneArt {
    private SceneArt() {}

    /** A picture on the graphics card, and its size. */
    record Pic(Identifier id, int w, int h) {
        /** Fills the box with it, cutting off what doesn't fit its shape. */
        void cover(Gfx g, int x, int y, int bw, int bh, int color) {
            float k = Math.min(w / (float) bw, h / (float) bh);
            int uw = Math.max(1, Math.round(bw * k)), vh = Math.max(1, Math.round(bh * k));
            g.blit(id, x, y, bw, bh, (w - uw) / 2f, (h - vh) / 2f, uw, vh, w, h, color);
        }
    }

    private interface Source { InputStream open() throws Exception; }

    private static final Map<String, CompletableFuture<Object[]>> READING = new HashMap<>();
    private static final Map<String, Pic> READY = new HashMap<>();

    private static Pic picture(String key, int most, Source from) {
        Pic p = READY.get(key);
        if (p != null) return p;
        var f = READING.computeIfAbsent(key, k -> CompletableFuture.supplyAsync(() -> {
            try (InputStream in = from.open()) {
                BufferedImage img = in == null ? null : ImageIO.read(in);
                if (img == null) return null;
                double s = Math.min(1, most / (double) Math.max(img.getWidth(), img.getHeight()));
                int w = Math.max(1, (int) Math.round(img.getWidth() * s)), h = Math.max(1, (int) Math.round(img.getHeight() * s));
                BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                var g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(img, 0, 0, w, h, null);
                g.dispose();
                return new Object[]{w, h, Gfx.sizes(w, h, out.getRGB(0, 0, w, h, null, 0, w))};
            } catch (Exception e) {
                Vantage.LOG.debug("The picture {} couldn't be read", k, e);
                return null;
            }
        }));
        if (!f.isDone()) return null;
        Object[] r = f.join();
        if (r == null) return null;
        int w = (int) r[0], h = (int) r[1];
        p = new Pic(Gfx.smooth("scene_" + key, (NativeImage[]) r[2]), w, h);
        READY.put(key, p);
        READING.remove(key);
        return p;
    }

    /** A small picture of this background, or null while it's being read (or when there's none). */
    static Pic small(int i) {
        if (i == Scenes.OWN) return !hasOwn() ? null : moving() ? film() : picture("own", 1024, () -> Files.newInputStream(own));
        String folder = Scenes.folder(i);
        if (folder == null) return picture("game", 512, () -> Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace("textures/gui/title/background/panorama_0.png")));
        return picture(folder, 512, () -> SceneArt.class.getResourceAsStream("/assets/vantage/scenes/" + folder + ".jpg"));
    }

    // ------------------------------------------------------------------ your own

    /** Your own background's file, or null. A new one gets a new name: Windows doesn't let go of a video that's playing. */
    private static Path own;
    private static boolean looked;

    private static final String NAME = "main-menu";
    private static final java.util.regex.Pattern FILES_LIKE = java.util.regex.Pattern.compile(NAME + "(-\\d+)?\\.(png|gif|mp4)");

    /** Every file that is or was your own background, the newest last. */
    private static java.util.List<Path> files() {
        try (var all = Files.list(Settings.dir())) {
            return all.filter(p -> FILES_LIKE.matcher(p.getFileName().toString()).matches())
                    .sorted(java.util.Comparator.comparingLong(SceneArt::number)).toList();
        } catch (java.io.IOException e) {
            return java.util.List.of();
        }
    }

    private static long number(Path p) {
        var m = FILES_LIKE.matcher(p.getFileName().toString());
        return m.matches() && m.group(1) != null ? Long.parseLong(m.group(1).substring(1)) : 0;   // main-menu.png is from before 2.0.2
    }

    static boolean hasOwn() {
        if (!looked) {
            looked = true;
            var all = files();
            own = all.isEmpty() ? null : all.get(all.size() - 1);
        }
        return own != null;
    }

    private static boolean moving() { return own != null && !own.toString().endsWith(".png"); }

    /** What {@link #take} made of a file: where it is now, and how big the picture is (0 for a moving one). */
    record Taken(Path file, int w, int h) {}

    /** Takes this picture, GIF or video as your own background. Throws with words for the person when it can't. Any thread but the game's. */
    static Taken take(Path from) {
        try {
            Files.createDirectories(Settings.dir());
            String name = NAME + "-" + System.currentTimeMillis();
            boolean gif = FilmGif.is(from);
            BufferedImage img = null;
            if (gif) {
                if (Files.size(from) > 100_000_000) throw new IllegalArgumentException("That GIF is too big. Pick one under 100 MB, or save it as an MP4.");
                try (var g = new FilmGif(from)) { gif = g.frames() > 1; }
            }
            if (!gif) {
                boolean film = film(from);
                if (!film && Files.size(from) > 60_000_000) throw new IllegalArgumentException("That picture is too big. Pick one under 60 MB.");
                img = film ? null : ImageIO.read(from.toFile());
                if (!film && img == null) throw new IllegalArgumentException("Overglow can't read that file. Use a PNG, JPG, GIF or MP4.");
            }
            Path tmp = Settings.dir().resolve(NAME + ".tmp"), to = Settings.dir().resolve(name + (img != null ? ".png" : gif ? ".gif" : ".mp4"));
            if (img != null) ImageIO.write(img, "png", tmp.toFile());
            else {
                if (Files.size(from) > 500_000_000) throw new IllegalArgumentException("That video is too big. Pick one under 500 MB.");
                try (Film.Source s = Film.open(from)) {   // plays a little of it first, to know that it can
                    for (int i = 0; i < 5; i++) {
                        Film.Shot shot = s.next();
                        if (shot == null && i == 0) throw new IllegalArgumentException("There's nothing to play in that file.");
                        if (shot != null) shot.paint(new int[s.w() * s.h()]);
                    }
                }
                Files.copy(from, tmp, StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
            return new Taken(to, img == null ? 0 : img.getWidth(), img == null ? 0 : img.getHeight());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception | LinkageError | OutOfMemoryError e) {
            Vantage.LOG.warn("{} couldn't be taken as a background", from, e);
            throw new IllegalArgumentException("That file couldn't be opened.");
        }
    }

    /** An MP4 or MOV, or a WebM or MKV, by how it starts. */
    private static boolean film(Path file) throws java.io.IOException {
        try (var in = Files.newInputStream(file)) {
            byte[] b = in.readNBytes(12);
            if (b.length < 12) return false;
            String kind = new String(b, 4, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
            return kind.equals("ftyp") || kind.equals("moov") || kind.equals("mdat") || kind.equals("wide") || (b[0] & 255) == 0x1A && (b[1] & 255) == 0x45 && (b[2] & 255) == 0xDF && (b[3] & 255) == 0xA3;
        }
    }

    /** This is your own background now. Render thread. */
    static void taken(Taken t) {
        stop();
        if (film != null) Gfx.release(film.id);
        film = null;
        if (still != null) Gfx.release(still.id);
        still = null;
        if (making != null) making.thenAccept(m -> { if (m != null) m.img.close(); });
        making = null;
        madeW = madeH = 0;
        since = 0;
        Pic old = READY.remove("own");
        READING.remove("own");
        if (old != null) Gfx.release(old.id);
        own = t.file;
        looked = true;
        vantage.data.Io.run(() -> {
            for (Path p : files()) if (!p.equals(t.file)) try {
                Files.deleteIfExists(p);
            } catch (java.io.IOException e) {
                Vantage.LOG.debug("An old background is still there: {}", p, e);   // goes with the next one
            }
        });
    }

    // Moving: a player that's only there while someone looks
    private static Film player;
    private static Pic film;
    /** When your own background was first there to see, for fading it in. */
    private static long since;

    private static Pic film() {
        if (player == null) player = new Film(own, "own_film");
        Pic p = player.now();
        if (p != null) film = p;
        return film;
    }

    private static void stop() {
        if (player != null) player.close();
        player = null;
    }

    /** Stops a video that hasn't been on the screen for this long. What it showed last stays, for when you're back. */
    static void rest(long ms) { if (player != null && player.unseen(ms)) stop(); }

    // Still: made as big as the screen, again when that changes
    private record Made(NativeImage img, int w, int h) {}

    private static CompletableFuture<Made> making;
    private static Pic still;
    private static int madeW, madeH, wantW, wantH, turnOf;
    private static long wantedAt;

    /** Your own background for a screen of this many dots, or null while it's being read. */
    static Pic background(int w, int h) {
        Pic p = moving() ? film() : still(w, h);
        if (p != null && since == 0) since = System.currentTimeMillis();
        return p;
    }

    /** How much of it to show, 0 to 255: it fades in the first time. */
    static int there() { return Stage.moves() ? (int) Math.min(255, (System.currentTimeMillis() - since) * 255 / 350) : 255; }

    private static Pic still(int w, int h) {
        long now = System.currentTimeMillis();
        if (w != wantW || h != wantH) {
            wantW = w;
            wantH = h;
            wantedAt = now;
        }
        if (making == null && (madeW != w || madeH != h) && (madeW == 0 || now - wantedAt > 250) && w > 0 && h > 0) {   // not at every step of pulling the window bigger
            madeW = w;
            madeH = h;
            Path file = own;
            making = CompletableFuture.supplyAsync(() -> {
                try {
                    BufferedImage img = ImageIO.read(file.toFile());
                    int iw = img.getWidth(), ih = img.getHeight();
                    int[] px = Fit.cover(img.getRGB(0, 0, iw, ih, null, 0, iw), iw, ih, w, h);
                    for (int i = 0; i < px.length; i++) px[i] = 0xFF000000 | (px[i] & 0xFF) << 16 | px[i] & 0xFF00 | px[i] >> 16 & 0xFF;
                    return new Made(Film.image(px, w, h), w, h);
                } catch (Exception | OutOfMemoryError e) {
                    Vantage.LOG.warn("Your own background couldn't be read", e);
                    return null;
                }
            });
        }
        if (making != null && making.isDone()) {
            Made m = making.join();
            making = null;
            if (m != null) {
                Pic old = still;
                still = new Pic(Gfx.smooth("own_still_" + (turnOf ^= 1), new NativeImage[]{m.img}), m.w, m.h);
                if (old != null) Gfx.release(old.id);
            }
        }
        return still;
    }

    // ------------------------------------------------------------------ glows

    private static Identifier soft;

    /** A soft round light in this colour, w wide and h tall around (cx, cy). */
    static void glow(Gfx g, int cx, int cy, int w, int h, int color) {
        if (soft == null) {
            int n = 128;
            int[] px = new int[n * n];
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                double d = Math.hypot(x - 63.5, y - 63.5) / 63.5, a = Math.max(0, 1 - d);
                px[y * n + x] = (int) Math.round(255 * a * a * (3 - 2 * a)) << 24 | 0xFFFFFF;
            }
            soft = Gfx.texture("soft_light", n, n, px);
        }
        g.blit(soft, cx - w / 2, cy - h / 2, w, h, 0, 0, 128, 128, 128, 128, color);
    }
}
