package vantix.draw;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import vantix.still.Shaders;

import java.nio.ByteBuffer;

/**
 * Where on the screen something glows. The game makes the lines around glowing things out of the whole screen, five times
 * over, however small the glowing thing is. Here only the part of the screen with something glowing is worked on.
 */
public final class Glow {
    private Glow() {}

    /** A line reaches 1 pixel for finding the edge and 3 for the blur; the rest is for rounding and the game's depth nudges. */
    private static final int REACH = 8;
    private static final float NEAR = 0.01f;

    /** What decides how the lines look. A pack that changes one of these may draw anywhere, so then the whole screen is used. */
    private static final String[] FILES = {
            "post_effect/entity_outline.json", "shaders/post/entity_sobel.fsh", "shaders/post/entity_outline_box_blur.fsh",
            "shaders/post/blit.fsh", "shaders/core/screenquad.vsh", "shaders/core/blit_screen.fsh",
            "shaders/core/rendertype_outline.vsh", "shaders/include/dynamictransforms.glsl", "shaders/include/projection.glsl",
            "shaders/include/globals.glsl"};

    private static final Matrix4f view = new Matrix4f(), clip = new Matrix4f();
    private static final Vector4f corner = new Vector4f();
    private static float left, bottom, right, top;
    private static boolean whole = true;
    private static @Nullable PostChain known;
    private static boolean usual;

    /** The glowing things themselves are being drawn. */
    public static boolean drawing;
    /** What was drawn last could be measured. */
    public static boolean told;
    /** The passes made now are those of the lines. */
    public static boolean adding;
    /** The finished lines are being laid over the picture. */
    public static boolean laying;

    /** At the start of a world's picture: nothing glows yet. */
    public static void start(Matrix4fc projection) {
        view.set(projection);
        left = bottom = Float.POSITIVE_INFINITY;
        right = top = Float.NEGATIVE_INFINITY;
        whole = false;
    }

    /** Something glows that can't be measured. */
    public static void whole() { whole = true; }

    public static boolean usual(@Nullable PostChain chain) {
        if (chain == null || Shaders.inUse()) return false;
        if (chain != known) {
            known = chain;
            usual = true;
            for (String file : FILES) {
                var found = Minecraft.getInstance().getResourceManager().getResource(Identifier.withDefaultNamespace(file));
                if (found.isPresent() && !found.get().sourcePackId().equals("vanilla")) usual = false;
            }
        }
        return usual;
    }

    /** The smallest box around a mesh's corners, joined to {@code box}; what isn't a number stays in it and is found later. */
    public static float[] measure(MeshData mesh, float @Nullable [] box) {
        if (box == null) {
            box = new float[]{Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                    Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        }
        ByteBuffer corners = mesh.vertexBuffer();
        int step = mesh.drawState().format().getVertexSize();
        long at = MemoryUtil.memAddress(corners), end = at + corners.remaining();
        float x0 = box[0], y0 = box[1], z0 = box[2], x1 = box[3], y1 = box[4], z1 = box[5];
        for (; at < end; at += step) {
            float x = MemoryUtil.memGetFloat(at), y = MemoryUtil.memGetFloat(at + 4), z = MemoryUtil.memGetFloat(at + 8);
            x0 = Math.min(x0, x);
            y0 = Math.min(y0, y);
            z0 = Math.min(z0, z);
            x1 = Math.max(x1, x);
            y1 = Math.max(y1, y);
            z1 = Math.max(z1, z);
        }
        box[0] = x0;
        box[1] = y0;
        box[2] = z0;
        box[3] = x1;
        box[4] = y1;
        box[5] = z1;
        return box;
    }

    public static boolean measurable(MeshData mesh) { return mesh.drawState().format() == DefaultVertexFormat.POSITION_TEX_COLOR; }

    /** A glowing thing with this box was drawn. */
    public static void add(float @Nullable [] box, @Nullable Matrix4fc model) {
        if (whole) return;
        if (box == null || model == null) {
            whole = true;
            return;
        }
        view.mul(model, clip);
        for (int i = 0; i < 8; i++) {
            clip.transform(corner.set(box[(i & 1) * 3], box[1 + (i >> 1 & 1) * 3], box[2 + (i >> 2) * 3], 1));
            float x = corner.x / corner.w, y = corner.y / corner.w;
            // Next to the camera or behind it, or not a number.
            if (!(corner.w > NEAR) || !Float.isFinite(x) || !Float.isFinite(y)) {
                whole = true;
                return;
            }
            left = Math.min(left, x);
            right = Math.max(right, x);
            bottom = Math.min(bottom, y);
            top = Math.max(top, y);
        }
    }

    /** The part to work on, as x, y, width and height, or null for all of it. With nothing in view it's a single pixel. */
    public static int @Nullable [] part(int width, int height) {
        if (whole || width < 1 || height < 1) return null;
        int x = from(left, width), y = from(bottom, height);
        return new int[]{x, y, Math.max(1, to(right, width) - x), Math.max(1, to(top, height) - y)};
    }

    private static int from(float at, int size) {
        return (int) Math.clamp(Math.floor((at + 1) / 2 * size) - REACH, 0, size - 1);
    }

    private static int to(float at, int size) {
        return (int) Math.clamp(Math.ceil((at + 1) / 2 * size) + REACH, 0, size);
    }
}
