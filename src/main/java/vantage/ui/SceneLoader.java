package vantage.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.CubeMapTexture;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import vantage.compat.Mc;
import vantage.config.Prefs;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Reads one background from the jar and keeps it on the graphics card while you're out of a world. Adapted from Aurora Client's TitleScenes (MIT, Kalib). */
final class SceneLoader {
    private SceneLoader() {}

    /** The order Minecraft's cube wants the six pictures in. */
    private static final int[] FACES = {1, 3, 5, 4, 0, 2};
    private static final int SIZE = 1152;

    private static String wanted;
    private static CompletableFuture<TextureContents> pending;
    private static Identifier shown;
    private static long shownAt;

    /** Takes the pixels over as a plain texture, so a resource reload doesn't look for it in the packs. */
    private static final class Owned extends AbstractTexture {
        Owned(CubeMapTexture cube) {
            texture = cube.getTexture();
            textureView = cube.getTextureView();
            sampler = cube.getSampler();
        }
    }

    static Identifier texture(Identifier original) {
        update();
        return shown != null && Prefs.Appearance.TITLE_MENU.on() ? shown : original;
    }

    /** How much of the picture is there, for fading it in: 1 once it has been up for a moment, 0 while it's being read. */
    static float there() {
        if (Scenes.folder(Prefs.Appearance.SCENE.i()) == null) return 1;
        return shown == null ? 0 : Math.min(1, (System.currentTimeMillis() - shownAt) / 450f);
    }

    /** Starts reading the picked one, and swaps it in when it's read. Render thread. */
    static void update() {
        String want = Scenes.folder(Prefs.Appearance.SCENE.i());
        if (!java.util.Objects.equals(want, wanted)) {
            if (pending != null) pending.thenAccept(TextureContents::close);
            pending = null;
            wanted = want;
            if (want == null) drop();
            else pending = CompletableFuture.supplyAsync(() -> {
                try {
                    return decode(want);
                } catch (IOException e) {
                    throw new CompletionException(e);
                }
            });
        }
        if (pending == null || !pending.isDone()) return;
        var done = pending;
        pending = null;
        try {
            Identifier id = Mc.id("panoramas/" + want), old = shown;
            var cube = new CubeMapTexture(id);
            cube.apply(done.join());
            var textures = Minecraft.getInstance().getTextureManager();
            textures.register(id, new Owned(cube));
            shown = id;
            shownAt = System.currentTimeMillis();
            if (old != null && !old.equals(id)) textures.release(old);
        } catch (RuntimeException | LinkageError e) {
            vantage.Vantage.LOG.warn("The background {} couldn't be shown", want, e);
        }
    }

    /** Lets the picture go once you're in a world: it's 30 MB of the graphics card's memory. */
    static void drop() {
        if (shown != null) Minecraft.getInstance().getTextureManager().release(shown);
        shown = null;
        wanted = null;
    }

    private static TextureContents decode(String folder) throws IOException {
        NativeImage pixels = new NativeImage(SIZE, SIZE * FACES.length, false);
        try {
            int[] line = new int[SIZE];
            for (int layer = 0; layer < FACES.length; layer++) {
                String path = "/assets/vantage/panoramas/" + folder + "/" + FACES[layer] + ".jpg";
                try (var in = SceneLoader.class.getResourceAsStream(path)) {
                    if (in == null) throw new IOException("Missing " + path);
                    var image = ImageIO.read(new MemoryCacheImageInputStream(in));
                    if (image == null || image.getWidth() != SIZE || image.getHeight() != SIZE) throw new IOException("Not a background: " + path);
                    for (int y = 0; y < SIZE; y++) {
                        image.getRGB(0, y, SIZE, 1, line, 0, SIZE);
                        int to = (layer + 1) * SIZE - y - 1;   // upside down, as Minecraft wants it
                        for (int x = 0; x < SIZE; x++) pixels.setPixel(x, to, line[x]);
                    }
                }
            }
            return new TextureContents(pixels, new TextureMetadataSection(true, false, MipmapStrategy.MEAN, 0));
        } catch (Throwable t) {
            pixels.close();
            throw t;
        }
    }
}
