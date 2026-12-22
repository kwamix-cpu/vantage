package vantix.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Math;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;
import vantix.Vantix;
import vantix.compat.Quads;
import vantix.config.Prefs;
import vantix.item.Flat;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

/**
 * Draws a whole mob or armour model in one go (Vantix 2.0.0-beta.2). The game walks through the model's parts, puts a new pair
 * of matrices on a stack for each, and hands over every box by itself. This keeps the matrices as plain numbers, works out
 * only the turns a part really has, and hands over the finished model once.
 */
public final class Models {
    private Models() {}

    /** What a part is made of, as numbers. On every {@link ModelPart}. */
    public interface Part {
        List<ModelPart.Cube> vantix$cubes();
        Map<String, ModelPart> vantix$children();
        Shape vantix$shape();
        void vantix$shape(Shape shape);
    }

    /** A part's boxes and the parts on it. */
    public static final class Shape {
        final int cubeCount, childCount;
        /** Every place a corner is at, once. */
        final float[] places;
        /** For each face: which way it looks. For each of its corners: which place, and the texture position. */
        final float[] normals;
        final long[] uvs;
        final int[] corners;
        final ModelPart[] children;
        /** Where each box starts in the list of faces, and its smallest and largest x, y and z. */
        final int[] starts;
        final float[] bounds;
        /** The side of its box each face is on: 0 and 1 for the ends of x, 2 and 3 for y, 4 and 5 for z. */
        final byte[] sides;
        /** Whether a box has all six sides, so nothing but the texture lets you see into it. */
        final boolean[] closed;
        /** Where the corners of each box start in the list of places. */
        final int[] firsts;
        /** For each texture and box: a bit for each side that isn't fully see-through, and SOLID if you can't see into it. */
        private final Map<Opaque.Pixels, byte[]> looks = new java.util.IdentityHashMap<>();
        private Opaque.@Nullable Pixels last;
        private byte[] lastLook = {};

        Shape(Part part) {
            List<ModelPart.Cube> cubes = part.vantix$cubes();
            cubeCount = cubes.size();
            childCount = part.vantix$children().size();
            children = part.vantix$children().values().toArray(ModelPart[]::new);
            int faces = 0;
            for (ModelPart.Cube c : cubes) faces += c.polygons.length;
            normals = new float[faces * 3];
            uvs = new long[faces * 4];
            corners = new int[faces * 4];
            float[] found = new float[faces * 12];
            int places = 0, face = 0, box = 0;
            starts = new int[cubeCount + 1];
            bounds = new float[cubeCount * 6];
            sides = new byte[faces];
            closed = new boolean[cubeCount];
            firsts = new int[cubeCount + 1];
            for (ModelPart.Cube c : cubes) {
                int first = places;
                for (ModelPart.Polygon p : c.polygons) {
                    normals[face * 3] = p.normal().x();
                    normals[face * 3 + 1] = p.normal().y();
                    normals[face * 3 + 2] = p.normal().z();
                    for (int i = 0; i < 4; i++) {
                        ModelPart.Vertex v = p.vertices()[i];
                        float x = v.worldX(), y = v.worldY(), z = v.worldZ();
                        int at = first;
                        while (at < places && (found[at * 3] != x || found[at * 3 + 1] != y || found[at * 3 + 2] != z)) at++;
                        if (at == places) {
                            found[at * 3] = x;
                            found[at * 3 + 1] = y;
                            found[at * 3 + 2] = z;
                            places++;
                        }
                        corners[face * 4 + i] = at;
                        uvs[face * 4 + i] = pair(Float.floatToRawIntBits(v.u()), Float.floatToRawIntBits(v.v()));
                    }
                    face++;
                }
                starts[box + 1] = face;
                firsts[box + 1] = places;
                closed[box] = measure(found, first, places, box);
                box++;
            }
            this.places = java.util.Arrays.copyOf(found, places * 3);
        }

        private boolean measure(float[] found, int first, int end, int box) {
            int b = box * 6;
            for (int i = 0; i < 3; i++) {
                float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
                for (int k = first; k < end; k++) {
                    min = Math.min(min, found[k * 3 + i]);
                    max = Math.max(max, found[k * 3 + i]);
                }
                bounds[b + i * 2] = min;
                bounds[b + i * 2 + 1] = max;
                if (max - min < 1e-4F) return false;
            }
            int all = 0;
            for (int f = starts[box]; f < starts[box + 1]; f++) {
                int side = -1;
                for (int s = 0; s < 6 && side < 0; s++) {
                    boolean on = true;
                    for (int c = f * 4; on && c < f * 4 + 4; c++) on = found[corners[c] * 3 + s / 2] == bounds[b + s];
                    if (on) side = s;
                }
                if (side < 0) return false;
                sides[f] = (byte) side;
                all |= 1 << side;
            }
            return all == 63 && starts[box + 1] - starts[box] == 6;
        }

        byte[] look(Opaque.Pixels texture) {
            if (last == texture) return lastLook;
            if (looks.size() > 64) looks.clear();
            byte[] look = looks.computeIfAbsent(texture, this::read);
            last = texture;
            return lastLook = look;
        }

        private byte[] read(Opaque.Pixels texture) {
            byte[] look = new byte[cubeCount];
            for (int b = 0; b < cubeCount; b++) {
                if (!closed[b]) {
                    look[b] = 63;
                    continue;
                }
                int bits = SOLID;
                for (int f = starts[b]; f < starts[b + 1]; f++) {
                    float u0 = Float.MAX_VALUE, v0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v1 = -Float.MAX_VALUE;
                    for (int c = f * 4; c < f * 4 + 4; c++) {
                        float u = Float.intBitsToFloat((int) uvs[c]), v = Float.intBitsToFloat((int) (uvs[c] >>> 32));
                        u0 = Math.min(u0, u); u1 = Math.max(u1, u);
                        v0 = Math.min(v0, v); v1 = Math.max(v1, v);
                    }
                    int seen = texture.look(u0, v0, u1, v1);
                    if (seen != Opaque.CLEAR) bits |= 1 << sides[f];
                    if (seen != Opaque.FULL) bits &= ~SOLID;
                }
                look[b] = (byte) bits;
            }
            return look;
        }

        /** Whether every face has four corners, as the game's own do. */
        static boolean plain(Part part) {
            for (ModelPart.Cube c : part.vantix$cubes()) for (ModelPart.Polygon p : c.polygons) if (p.vertices().length != 4) return false;
            return true;
        }
    }

    private static final int SOLID = 64;
    /** Position (12), turning for normals (9). */
    private static final int LEVEL = 21;
    private static final int DEEPEST = 24;
    private static final float[] M = new float[LEVEL * (DEEPEST + 1)];
    /** Where each corner ends up: x and y, then z and the colour, as they lie in the buffer. */
    private static long[] moved = new long[128];
    private static long buffer;
    private static int room, used, light, overlay, color;
    /** Another mod that changes how models are drawn has the last word: 0 not looked yet, 1 none, 2 there is one. */
    private static int others;
    private static final java.util.Set<String> KNOWN = java.util.Set.of("vantix.", "net.caffeinemc.mods.sodium.", "org.polyfrost.polydium.", "net.fabricmc.fabric.");

    private static boolean alone() {
        if (others == 0) {
            others = 1;
            for (Class<?> c : List.of(ModelPart.class, ModelPart.Cube.class)) for (Method m : c.getDeclaredMethods()) {
                MixinMerged from = m.getAnnotation(MixinMerged.class);
                if (from == null || KNOWN.stream().anyMatch(from.mixin()::startsWith)) continue;
                others = 2;
                Vantix.LOG.info("{} changes models, so Vantix leaves drawing them to the game", from.mixin());
                return false;
            }
        }
        return others == 1;
    }

    /** What the next model is drawn with, when it is part of the world and its texture hides what is behind it. */
    private static Opaque.@Nullable Pixels texture;
    /** Whether fully see-through spots of the texture aren't drawn at all. */
    private static boolean holes;

    public static void with(@Nullable RenderType type) {
        Opaque.Use use = type == null || !Flat.inWorld() ? null : Opaque.of(type);
        texture = use == null ? null : use.pixels();
        holes = use != null && use.holes();
    }

    /** Draws the model, or says that the game should. */
    public static boolean draw(ModelPart root, PoseStack.Pose pose, VertexConsumer to, int light, int overlay, int color) {
        if (!Prefs.Performance.FAST_MODELS.on() || !alone() || !Quads.takes(to)) return false;
        Matrix4f p = pose.pose();
        Matrix3f n = pose.normal();
        float[] m = M;
        m[0] = p.m00(); m[1] = p.m01(); m[2] = p.m02();
        m[3] = p.m10(); m[4] = p.m11(); m[5] = p.m12();
        m[6] = p.m20(); m[7] = p.m21(); m[8] = p.m22();
        m[9] = p.m30(); m[10] = p.m31(); m[11] = p.m32();
        m[12] = n.m00(); m[13] = n.m01(); m[14] = n.m02();
        m[15] = n.m10(); m[16] = n.m11(); m[17] = n.m12();
        m[18] = n.m20(); m[19] = n.m21(); m[20] = n.m22();
        used = 0;
        Models.light = light;
        Models.overlay = overlay;
        if (color >>> 24 != 255) texture = null;
        Models.color = color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16;
        if (!part(root, 0)) return false;
        if (used > 0) Quads.push(to, buffer, used / Flat.STRIDE);
        return true;
    }

    private static boolean part(ModelPart part, int parent) {
        if (!part.visible) return true;
        Part own = (Part) (Object) part;
        Shape s = own.vantix$shape();
        if (s == null || s.cubeCount != own.vantix$cubes().size() || s.childCount != own.vantix$children().size()) {
            if (!Shape.plain(own)) return false;
            own.vantix$shape(s = new Shape(own));
        }
        if (s.cubeCount == 0 && s.childCount == 0) return true;
        int at = parent + LEVEL;
        if (at + LEVEL > M.length) return false;
        place(part, M, parent, at);
        if (!part.skipDraw && s.corners.length > 0) boxes(s, M, at);
        for (ModelPart child : s.children) if (!part(child, at)) return false;
        return true;
    }

    /** The part's own matrices, from those of what it is on: moved, then turned (x first, then y, then z), then scaled. */
    static void place(ModelPart part, float[] m, int p, int o) {
        float x = part.x / 16F, y = part.y / 16F, z = part.z / 16F;
        m[o + 9] = m[p] * x + m[p + 3] * y + m[p + 6] * z + m[p + 9];
        m[o + 10] = m[p + 1] * x + m[p + 4] * y + m[p + 7] * z + m[p + 10];
        m[o + 11] = m[p + 2] * x + m[p + 5] * y + m[p + 8] * z + m[p + 11];
        float ax = part.xRot, ay = part.yRot, az = part.zRot;
        if (ax == 0 && ay == 0 && az == 0) {
            System.arraycopy(m, p, m, o, 9);
            System.arraycopy(m, p + 12, m, o + 12, 9);
        } else {
            float sx = 0, cx = 1, sy = 0, cy = 1, sz = 0, cz = 1;
            if (ax != 0) { sx = Math.sin(ax); cx = Math.cosFromSin(sx, ax); }
            if (ay != 0) { sy = Math.sin(ay); cy = Math.cosFromSin(sy, ay); }
            if (az != 0) { sz = Math.sin(az); cz = Math.cosFromSin(sz, az); }
            float r00 = cz * cy, r01 = sz * cy, r02 = -sy;
            float r10 = cz * sy * sx - sz * cx, r11 = sz * sy * sx + cz * cx, r12 = cy * sx;
            float r20 = cz * sy * cx + sz * sx, r21 = sz * sy * cx - cz * sx, r22 = cy * cx;
            for (int from = p, to = o; from <= p + 12; from += 12, to += 12) {
                for (int row = 0; row < 3; row++) {
                    float a = m[from + row], b = m[from + 3 + row], c = m[from + 6 + row];
                    m[to + row] = a * r00 + b * r01 + c * r02;
                    m[to + 3 + row] = a * r10 + b * r11 + c * r12;
                    m[to + 6 + row] = a * r20 + b * r21 + c * r22;
                }
            }
        }
        float ex = part.xScale, ey = part.yScale, ez = part.zScale;
        if (ex != 1 || ey != 1 || ez != 1) {
            // normals go the other way, and are given their length back when they're written
            float nx = ex == 0 ? 0 : 1 / ex, ny = ey == 0 ? 0 : 1 / ey, nz = ez == 0 ? 0 : 1 / ez;
            for (int i = 0; i < 3; i++) {
                m[o + i] *= ex; m[o + 3 + i] *= ey; m[o + 6 + i] *= ez;
                m[o + 12 + i] *= nx; m[o + 15 + i] *= ny; m[o + 18 + i] *= nz;
            }
        }
    }

    private static void boxes(Shape s, float[] m, int o) {
        float[] from = s.places;
        int n = from.length;
        if (moved.length < n) moved = new long[n * 2];
        long[] at = moved;
        int color = Models.color;
        float m00 = m[o], m01 = m[o + 1], m02 = m[o + 2], m10 = m[o + 3], m11 = m[o + 4], m12 = m[o + 5];
        float m20 = m[o + 6], m21 = m[o + 7], m22 = m[o + 8], m30 = m[o + 9], m31 = m[o + 10], m32 = m[o + 11];
        float n00 = m[o + 12], n01 = m[o + 13], n02 = m[o + 14], n10 = m[o + 15], n11 = m[o + 16], n12 = m[o + 17];
        float n20 = m[o + 18], n21 = m[o + 19], n22 = m[o + 20];
        int[] corners = s.corners;
        float[] normals = s.normals;
        long[] uvs = s.uvs;
        int size = corners.length * Flat.STRIDE;
        if (room < used + size) grow(used + size);
        long out = buffer + used;
        long lit = pair(overlay, light);
        byte[] look = texture == null ? null : s.look(texture);
        float ex = 0, ey = 0, ez = 0, slack = 0;
        if (look != null) {
            // where the camera is, seen from this part
            float a = m11 * m22 - m12 * m21, b = m12 * m20 - m10 * m22, c = m10 * m21 - m11 * m20;
            float det = m00 * a + m01 * b + m02 * c;
            float small = Math.min(m00 * m00 + m01 * m01 + m02 * m02, Math.min(m10 * m10 + m11 * m11 + m12 * m12, m20 * m20 + m21 * m21 + m22 * m22));
            if (Math.abs(det) < 1e-12F || small < 1e-8F) look = null;
            else {
                ex = -(a * m30 + b * m31 + c * m32) / det;
                ey = -((m02 * m21 - m01 * m22) * m30 + (m00 * m22 - m02 * m20) * m31 + (m01 * m20 - m00 * m21) * m32) / det;
                ez = -((m01 * m12 - m02 * m11) * m30 + (m02 * m10 - m00 * m12) * m31 + (m00 * m11 - m01 * m10) * m32) / det;
                slack = Flat.SWAY / Math.sqrt(small);
            }
        }
        float[] q = s.bounds;
        for (int box = 0; box < s.cubeCount; box++) {
            int seen = 63;
            if (look != null) {
                int bits = look[box], k = box * 6;
                if (holes) seen = bits & 63;
                if ((bits & SOLID) != 0) {
                    seen = (ex < q[k] + slack ? 1 : 0) | (ex > q[k + 1] - slack ? 2 : 0) | (ey < q[k + 2] + slack ? 4 : 0)
                            | (ey > q[k + 3] - slack ? 8 : 0) | (ez < q[k + 4] + slack ? 16 : 0) | (ez > q[k + 5] - slack ? 32 : 0);
                }
                if (seen == 0) continue;
            }
            for (int i = s.firsts[box] * 3, k = s.firsts[box] * 2, end = s.firsts[box + 1] * 3; i < end; i += 3, k += 2) {
                float x = from[i], y = from[i + 1], z = from[i + 2];
                at[k] = pair(Float.floatToRawIntBits(m00 * x + m10 * y + m20 * z + m30), Float.floatToRawIntBits(m01 * x + m11 * y + m21 * z + m31));
                at[k + 1] = pair(Float.floatToRawIntBits(m02 * x + m12 * y + m22 * z + m32), color);
            }
            for (int face = s.starts[box], last = s.starts[box + 1]; face < last; face++) {
                if ((seen >> s.sides[face] & 1) == 0) continue;
                int f = face * 3, c = face * 4;
                float a = normals[f], b = normals[f + 1], d = normals[f + 2];
                float nx = n00 * a + n10 * b + n20 * d, ny = n01 * a + n11 * b + n21 * d, nz = n02 * a + n12 * b + n22 * d;
                float len = nx * nx + ny * ny + nz * nz;
                if (len != 0 && Math.abs(len - 1) > 1e-4F) {
                    len = 1 / Math.sqrt(len);
                    nx *= len; ny *= len; nz *= len;
                }
                int normal = Flat.pack(nx) | Flat.pack(ny) << 8 | Flat.pack(nz) << 16;
                for (int end = c + 4; c < end; c++, out += Flat.STRIDE) {
                    int i = corners[c] * 2;
                    MemoryUtil.memPutLong(out, at[i]);
                    MemoryUtil.memPutLong(out + 8, at[i + 1]);
                    MemoryUtil.memPutLong(out + 16, uvs[c]);
                    MemoryUtil.memPutLong(out + 24, lit);
                    MemoryUtil.memPutInt(out + 32, normal);
                }
            }
        }
        used = (int) (out - buffer);
    }

    /** Two numbers next to each other in the buffer. */
    private static long pair(int first, int second) { return (second & 0xFFFFFFFFL) << 32 | first & 0xFFFFFFFFL; }

    private static void grow(int needed) {
        room = Math.max(1 << 16, needed * 2);
        buffer = MemoryUtil.nmemRealloc(buffer, room);
        if (buffer == 0) throw new OutOfMemoryError("Vantix model buffer");
    }
}
