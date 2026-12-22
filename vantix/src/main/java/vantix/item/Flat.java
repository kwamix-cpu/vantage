package vantix.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import vantix.compat.Quads;
import vantix.config.Prefs;

import java.util.List;

/**
 * Item models as plain numbers (Vantix 2.0.0-beta.2). A sword is around a hundred small faces, each its own object with four
 * more for its corners, and the game walks through all of them for every sword in view on every frame. Here each model is
 * read once into one array, and drawing it is one pass over that array. Faces that point away from the camera, which the
 * graphics card would throw away anyway, are left out before they're sent to it.
 */
public final class Flat {
    /** Position, texture position. */
    private static final int CORNER = 5, FACE = CORNER * 4;
    /** Bytes of a corner in the game's entity format. */
    public static final int STRIDE = 36;
    /** The camera can sway this far, in blocks, from where the poses say it is (view bobbing). */
    public static final float SWAY = 0.35F;
    private static final int MOST_MODELS = 2048;
    /** Models are forgotten now and then, so those of an old resource pack don't stay. */
    private static final int FORGET_TICKS = 6000;

    private static final Reference2ObjectOpenHashMap<Object, Flat> MODELS = new Reference2ObjectOpenHashMap<>();
    private static long buffer;
    private static int room, ticks;
    private static boolean world, shaders;
    private static final int[] NORMALS = new int[6];
    private static final Vector3f V = new Vector3f();

    private final Object[] faces;
    private final float[] corners;
    /** Which way each face looks, and how far along that it is: x, y, z, distance. */
    private final float[] planes;
    private final byte[] sides;
    private final int[] tints, glow;
    /** What each face is drawn with, on versions where that is up to the face. */
    public final Object[] types;
    private final Object[] moving;
    /** Another model that starts with the same face. */
    private final @Nullable Flat next;

    private Flat(List<?> quads, @Nullable Flat next) {
        int n = quads.size();
        faces = quads.toArray();
        corners = new float[n * FACE];
        planes = new float[n * 4];
        sides = new byte[n];
        tints = new int[n];
        glow = new int[n];
        types = new Object[n];
        java.util.Set<Object> anim = new java.util.LinkedHashSet<>();
        for (int i = 0; i < n; i++) {
            Object q = faces[i];
            Quads.corners(q, corners, i * FACE);
            plane(corners, i * FACE, planes, i * 4);
            sides[i] = (byte) Quads.side(q).get3DDataValue();
            tints[i] = Quads.tint(q);
            glow[i] = Quads.glow(q);
            types[i] = Quads.type(q);
            Object sprite = Quads.movingSprite(q);
            if (sprite != null) anim.add(sprite);
        }
        moving = anim.toArray();
        this.next = next;
    }

    /** The plane of a face, looking the way its corners go round. A face with no area gets no direction and always counts as seen. */
    static void plane(float[] c, int at, float[] out, int to) {
        float ax = c[at + 10] - c[at], ay = c[at + 11] - c[at + 1], az = c[at + 12] - c[at + 2];
        float bx = c[at + 15] - c[at + 5], by = c[at + 16] - c[at + 6], bz = c[at + 17] - c[at + 7];
        float x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx;
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len < 1e-7F) {
            out[to] = out[to + 1] = out[to + 2] = out[to + 3] = 0;
            return;
        }
        x /= len; y /= len; z /= len;
        out[to] = x;
        out[to + 1] = y;
        out[to + 2] = z;
        out[to + 3] = x * c[at] + y * c[at + 1] + z * c[at + 2];
    }

    public static void tick() {
        if (++ticks % 20 == 0) shaders = vantix.still.Shaders.inUse();
        if (ticks % FORGET_TICKS == 0) MODELS.clear();
    }

    /** Set while the world is drawn. Only there is the camera where the poses start from. */
    public static void world(boolean on) { world = on; }

    public static boolean inWorld() { return world && !shaders; }

    /** The model made of these faces, or null when the game should draw it itself. */
    public static @Nullable Flat of(List<?> quads) {
        int n = quads.size();
        if (n == 0 || shaders || !Prefs.Performance.FLAT_ITEMS.on()) return null;
        Object first = quads.get(0);
        Flat head = MODELS.get(first);
        for (Flat f = head; f != null; f = f.next) if (f.is(quads, n)) return f;
        if (MODELS.size() >= MOST_MODELS) {
            MODELS.clear();
            head = null;
        }
        // many different models that start alike are put together anew each time: not worth keeping
        int alike = 0;
        for (Flat f = head; f != null; f = f.next) alike++;
        Flat made = new Flat(quads, alike < 16 ? head : null);
        MODELS.put(first, made);
        return made;
    }

    private boolean is(List<?> quads, int n) {
        if (faces.length != n) return false;
        for (int i = 0; i < n; i++) if (faces[i] != quads.get(i)) return false;
        return true;
    }

    public int size() { return faces.length; }

    /** The first face after {@code from} that is drawn with something else. */
    public int sameUntil(int from) {
        int i = from + 1;
        while (i < types.length && types[i] == types[from]) i++;
        return i;
    }

    /**
     * Writes faces {@code from} to {@code to} for {@link #send}, and says how many corners that is.
     *
     * @param hide whether what draws them leaves out faces seen from behind
     */
    public int write(PoseStack.Pose pose, int from, int to, int[] colors, int light, int overlay, boolean hide) {
        if (room < (to - from) * 4 * STRIDE) {
            room = Math.max(1 << 15, (to - from) * 4 * STRIDE);
            buffer = MemoryUtil.nmemRealloc(buffer, room);
            if (buffer == 0) throw new OutOfMemoryError("Vantix item buffer");
        }
        Matrix4f m = pose.pose();
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12();
        float m20 = m.m20(), m21 = m.m21(), m22 = m.m22(), m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        float ex = 0, ey = 0, ez = 0, slack = 0, facing = 1;
        hide &= world;
        if (hide) {
            // where the camera is, seen from the model
            float a = m11 * m22 - m12 * m21, b = m12 * m20 - m10 * m22, c = m10 * m21 - m11 * m20;
            float det = m00 * a + m01 * b + m02 * c;
            float small = Math.min(m00 * m00 + m01 * m01 + m02 * m02, Math.min(m10 * m10 + m11 * m11 + m12 * m12, m20 * m20 + m21 * m21 + m22 * m22));
            if (Math.abs(det) < 1e-12F || small < 1e-8F) hide = false;
            else {
                ex = -(a * m30 + b * m31 + c * m32) / det;
                ey = -((m02 * m21 - m01 * m22) * m30 + (m00 * m22 - m02 * m20) * m31 + (m01 * m20 - m00 * m21) * m32) / det;
                ez = -((m01 * m12 - m02 * m11) * m30 + (m02 * m10 - m00 * m12) * m31 + (m00 * m11 - m01 * m10) * m32) / det;
                slack = SWAY / (float) Math.sqrt(small);
                facing = det < 0 ? -1 : 1;
            }
        }
        for (Quads.Side s : Quads.SIDES) {
            pose.transformNormal(s.x(), s.y(), s.z(), V);
            NORMALS[s.id()] = pack(V.x) | pack(V.y) << 8 | pack(V.z) << 16;
        }
        float[] c = corners, p = planes;
        long out = buffer;
        for (int i = from; i < to; i++) {
            if (hide && facing * (p[i * 4] * ex + p[i * 4 + 1] * ey + p[i * 4 + 2] * ez - p[i * 4 + 3]) < -slack) continue;
            int tint = tints[i], color = tint >= 0 && tint < colors.length ? abgr(colors[tint]) : -1;
            int lit = glow[i] == 0 ? light : Quads.light(light, glow[i]), normal = NORMALS[sides[i]];
            for (int k = i * FACE, end = k + FACE; k < end; k += CORNER, out += STRIDE) {
                float x = c[k], y = c[k + 1], z = c[k + 2];
                MemoryUtil.memPutFloat(out, m00 * x + m10 * y + m20 * z + m30);
                MemoryUtil.memPutFloat(out + 4, m01 * x + m11 * y + m21 * z + m31);
                MemoryUtil.memPutFloat(out + 8, m02 * x + m12 * y + m22 * z + m32);
                MemoryUtil.memPutInt(out + 12, color);
                MemoryUtil.memPutFloat(out + 16, c[k + 3]);
                MemoryUtil.memPutFloat(out + 20, c[k + 4]);
                MemoryUtil.memPutInt(out + 24, overlay);
                MemoryUtil.memPutInt(out + 28, lit);
                MemoryUtil.memPutInt(out + 32, normal);
            }
        }
        return (int) ((out - buffer) / STRIDE);
    }

    public static int pack(float v) { return (int) (Math.max(-1, Math.min(1, v)) * 127) & 255; }

    private static int abgr(int argb) { return argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16; }

    /** Hands over what {@link #write} wrote. */
    public void send(VertexConsumer to, int count) {
        for (Object sprite : moving) Quads.keepMoving(sprite);
        if (count > 0) Quads.push(to, buffer, count);
    }
}
