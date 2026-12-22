package vantix.terrain;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.lwjgl.system.MemoryUtil;

/**
 * Corners of chunks as they're made: where, color, where on the texture, light and which way it faces. The fluids write into one like
 * into anything else, so they get moved to where the section is in its {@link Region} on the way.
 */
final class Pile implements VertexConsumer {
    static final int STRIDE = 32;
    private long memory;
    private int size;
    int used;
    float x, y, z;

    /** Where to write that many bytes. */
    long room(int bytes) {
        if (used + bytes > size) {
            int to = Math.max(size * 2, Math.max(8192, used + bytes));
            memory = MemoryUtil.nmemReallocChecked(memory, to);
            size = to;
        }
        long at = memory + used;
        used += bytes;
        return at;
    }

    long start() { return memory; }

    @Override public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        long p = room(STRIDE);
        MemoryUtil.memPutFloat(p, x + this.x);
        MemoryUtil.memPutFloat(p + 4, y + this.y);
        MemoryUtil.memPutFloat(p + 8, z + this.z);
        MemoryUtil.memPutInt(p + 12, swap(color));
        MemoryUtil.memPutFloat(p + 16, u);
        MemoryUtil.memPutFloat(p + 20, v);
        MemoryUtil.memPutInt(p + 24, light);
        MemoryUtil.memPutInt(p + 28, way(nx, ny, nz));
    }

    static int way(float x, float y, float z) { return (int) (x * 127) & 0xFF | ((int) (y * 127) & 0xFF) << 8 | ((int) (z * 127) & 0xFF) << 16; }

    static int swap(int color) { return color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16; }

    // the long way, for fluids of other mods

    private long last() { return memory + used - STRIDE; }

    @Override public VertexConsumer addVertex(float x, float y, float z) {
        addVertex(x, y, z, -1, 0, 0, 0, 0, 0, 0, 0);
        return this;
    }

    @Override public VertexConsumer setColor(int r, int g, int b, int a) {
        MemoryUtil.memPutInt(last() + 12, a << 24 | b << 16 | g << 8 | r);
        return this;
    }

    @Override public VertexConsumer setColor(int color) {
        MemoryUtil.memPutInt(last() + 12, swap(color));
        return this;
    }

    @Override public VertexConsumer setUv(float u, float v) {
        MemoryUtil.memPutFloat(last() + 16, u);
        MemoryUtil.memPutFloat(last() + 20, v);
        return this;
    }

    @Override public VertexConsumer setUv1(int u, int v) { return this; }

    @Override public VertexConsumer setUv2(int u, int v) {
        MemoryUtil.memPutInt(last() + 24, u & 0xFFFF | v << 16);
        return this;
    }

    @Override public VertexConsumer setNormal(float x, float y, float z) {
        MemoryUtil.memPutInt(last() + 28, way(x, y, z));
        return this;
    }

    @Override public VertexConsumer setLineWidth(float width) { return this; }
}
