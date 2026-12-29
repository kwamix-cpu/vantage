package vantage.ui;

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
                int[] px = out.getRGB(0, 0, w, h, null, 0, w);
                return new Object[]{w, h, px};
            } catch (Exception e) {
                Vantage.LOG.debug("The picture {} couldn't be read", k, e);
                return null;
            }
        }));
        if (!f.isDone()) return null;
        Object[] r = f.join();
        if (r == null) return null;
        int w = (int) r[0], h = (int) r[1];
        p = new Pic(Gfx.texture("scene_" + key, w, h, (int[]) r[2]), w, h);
        READY.put(key, p);
        READING.remove(key);
        return p;
    }

    /** A small picture of this background, or null while it's being read (or when there's none). */
    static Pic small(int i) {
        if (i == Scenes.OWN) return own();
        String folder = Scenes.folder(i);
        if (folder == null) return picture("game", 512, () -> Minecraft.getInstance().getResourceManager().open(Identifier.withDefaultNamespace("textures/gui/title/background/panorama_0.png")));
        return picture(folder, 512, () -> SceneArt.class.getResourceAsStream("/assets/vantage/scenes/" + folder + ".jpg"));
    }

    private static Path file() { return Settings.dir().resolve("main-menu.png"); }

    static boolean hasOwn() { return Files.exists(file()); }

    /** Your own background, or null. */
    static Pic own() { return hasOwn() || READY.containsKey("own") ? picture("own", 2560, () -> Files.newInputStream(file())) : null; }

    /** Takes this picture as your own background. Null when it worked, else what's wrong with it. Any thread. */
    static String take(Path from) {
        try {
            if (Files.size(from) > 40_000_000) return "That picture is too big. Pick one under 40 MB.";
            BufferedImage img = ImageIO.read(from.toFile());
            if (img == null) return "That file isn't a picture Overglow can read. Use a PNG or JPG.";
            Files.createDirectories(Settings.dir());
            Path tmp = Settings.dir().resolve("main-menu.tmp");
            ImageIO.write(img, "png", tmp.toFile());
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
            return null;
        } catch (Exception e) {
            return "That picture couldn't be opened.";
        }
    }

    /** Your own background changed: reads it again. Render thread. */
    static void taken() {
        Pic old = READY.remove("own");
        READING.remove("own");
        if (old != null) Minecraft.getInstance().getTextureManager().release(old.id);
    }

    // ------------------------------------------------------------------ glows

    private static Identifier soft, corner;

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

    /** The logo's colours, fading out of the bottom right corner of the screen: w wide, h tall. */
    static void corner(Gfx g, int right, int bottom, int w, int h, float alpha) {
        if (corner == null) {
            int n = 160;
            int[] px = new int[n * n];
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                double d = Math.hypot(n - x - 0.5, n - y - 0.5) / n;
                // violet in the corner, then mint, then cyan, as in the logo
                int c = d < 0.38 ? Theme.mix(0x888F9BFF, 0x4062EFC1, (float) (d / 0.38)) : d < 0.58 ? Theme.mix(0x4062EFC1, 0x1C22C3E6, (float) ((d - 0.38) / 0.2))
                        : Theme.mix(0x1C22C3E6, 0x0022C3E6, (float) Math.min(1, (d - 0.58) / 0.3));
                px[y * n + x] = c;
            }
            corner = Gfx.texture("corner_light", n, n, px);
        }
        g.blit(corner, right - w, bottom - h, w, h, 0, 0, 160, 160, 160, 160, Math.round(255 * alpha) << 24 | 0xFFFFFF);
    }

    /** The logo's colours from left (clear) to right, for a thin line. */
    static void line(Gfx g, int x, int y, int w, int h) {
        int[] c = {0x0022C3E6, 0xFF22C3E6, 0xFF62EFC1, 0xFF8F9BFF};
        int steps = 48;
        for (int i = 0; i < steps; i++) {
            float t = (i + 0.5f) / steps * 3;
            int k = Math.min(2, (int) t);
            g.fill(x + w * i / steps, y, x + w * (i + 1) / steps, y + h, Theme.mix(c[k], c[k + 1], t - k));
        }
    }

}
