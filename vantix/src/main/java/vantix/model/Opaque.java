package vantix.model;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import vantix.compat.Quads;

import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which parts of a mob's or armour's texture you can't see through. The inside of a box without any see-through spots never
 * shows, so {@link Models} leaves out the sides that point away from you. A texture is read once, off the game's thread, and
 * until then its boxes are drawn whole.
 */
public final class Opaque {
    /** The solid spots of one texture, once they are known. */
    static final class Pixels {
        /** How see-through each spot is: 0 fully, 255 not at all. */
        private volatile byte @Nullable [] alpha;
        private int width, height;

        boolean known() { return alpha != null; }

        /** Whether the part between these texture positions is FULL, CLEAR, or neither. */
        int look(float u0, float v0, float u1, float v1) {
            byte[] s = alpha;
            int x0 = (int) Math.floor(u0 * width + 0.01F), x1 = (int) Math.ceil(u1 * width - 0.01F);
            int y0 = (int) Math.floor(v0 * height + 0.01F), y1 = (int) Math.ceil(v1 * height - 0.01F);
            if (s == null || x0 < 0 || y0 < 0 || x1 > width || y1 > height || x0 >= x1 || y0 >= y1) return MIXED;
            byte first = s[y0 * width + x0];
            if (first != 0 && first != -1) return MIXED;
            for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) if (s[y * width + x] != first) return MIXED;
            return first == 0 ? CLEAR : FULL;
        }
    }

    /** A texture as one way of drawing uses it: with holes, its fully see-through spots aren't drawn. */
    record Use(Pixels pixels, boolean holes) {}

    static final int CLEAR = 0, MIXED = 1, FULL = 2;

    private Opaque() {}

    private static final Pixels NONE = new Pixels();
    private static final Pixels SKIN = skin();
    private static final Map<Identifier, Pixels> TEXTURES = new ConcurrentHashMap<>();
    private static final Map<RenderType, Use> TYPES = new java.util.IdentityHashMap<>();

    /** The game itself fills in the see-through spots of the inner layer of every player's skin. */
    private static Pixels skin() {
        Pixels p = new Pixels();
        p.width = p.height = 64;
        byte[] s = new byte[64 * 64];
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) s[y * 64 + x] = (byte) ((y < 16 ? x < 32 : y < 32 || y >= 48 && x >= 16 && x < 48) ? 255 : 1);
        p.alpha = s;
        return p;
    }

    static @Nullable Use of(RenderType type) {
        Use use = TYPES.get(type);
        if (use == null) {
            if (TYPES.size() > 4096) TYPES.clear();
            Identifier id = Quads.texture(type);
            // a solid one draws every spot, and a glowing one adds its colour even where it is see-through
            String name = type.toString();
            name = name.substring(0, Math.max(0, name.indexOf(':')));
            TYPES.put(type, use = new Use(id == null ? NONE : of(id), !name.contains("solid") && !name.contains("eyes") && !name.contains("beam")));
        }
        return use.pixels.known() ? use : null;
    }

    private static Pixels of(Identifier id) {
        if (id.getNamespace().equals("minecraft") && id.getPath().startsWith("skins/")) return SKIN;
        return TEXTURES.computeIfAbsent(id, i -> {
            Pixels p = new Pixels();
            var from = Minecraft.getInstance().getResourceManager().getResource(i);
            if (from.isPresent()) CompletableFuture.runAsync(() -> {
                try (InputStream in = from.get().open(); NativeImage image = NativeImage.read(in)) {
                    p.width = image.getWidth();
                    p.height = image.getHeight();
                    byte[] s = new byte[p.width * p.height];
                    for (int y = 0; y < p.height; y++) for (int x = 0; x < p.width; x++) s[y * p.width + x] = (byte) (image.getPixel(x, y) >>> 24);
                    p.alpha = s;
                } catch (Exception e) {
                    // drawn whole, as the game does
                }
            });
            return p;
        });
    }

    /** After the resource packs change. */
    public static void forget() {
        TEXTURES.clear();
        TYPES.clear();
    }
}
