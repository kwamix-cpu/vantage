package vantix.draw;

import com.mojang.blaze3d.vertex.CompactVectorArray;
import org.joml.Vector3fc;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Sorting of see-through faces: their middles are read, and their order is written, straight from and to memory. */
public final class FarCorners {
    private FarCorners() {}

    /** The middles of faces with four corners each, whose place is {@code offset} bytes into a corner. False if they can't be read here. */
    public static boolean middles(ByteBuffer from, int corners, int size, int offset, CompactVectorArray to, int at) {
        int n = corners / 4;
        if (!from.isDirect() || from.order() != ByteOrder.nativeOrder() || (long) n * size * 4 > from.remaining()) return false;
        float[] all = to.contents;
        long p = MemoryUtil.memAddress(from) + offset;
        for (int i = 0, k = at * 3; i < n; i++, p += size * 4L) {
            long q = p + size * 2L;
            all[k++] = (MemoryUtil.memGetFloat(p) + MemoryUtil.memGetFloat(q)) / 2;
            all[k++] = (MemoryUtil.memGetFloat(p + 4) + MemoryUtil.memGetFloat(q + 4)) / 2;
            all[k++] = (MemoryUtil.memGetFloat(p + 8) + MemoryUtil.memGetFloat(q + 8)) / 2;
        }
        return true;
    }

    public static int[] order(CompactVectorArray points, Vector3fc from) {
        float[] all = points.contents;
        return FarFirst.order(points.size(), i -> from.distanceSquared(all[i * 3], all[i * 3 + 1], all[i * 3 + 2]));
    }

    /** Two triangles for each face. */
    public static void write(int[] order, long to, boolean small) {
        if (small) {
            for (int face : order) {
                int a = face * 4;
                MemoryUtil.memPutInt(to, a & 0xFFFF | a + 1 << 16);
                MemoryUtil.memPutInt(to + 4, a + 2 & 0xFFFF | a + 2 << 16);
                MemoryUtil.memPutInt(to + 8, a + 3 & 0xFFFF | a << 16);
                to += 12;
            }
            return;
        }
        for (int face : order) {
            int a = face * 4;
            MemoryUtil.memPutInt(to, a);
            MemoryUtil.memPutInt(to + 4, a + 1);
            MemoryUtil.memPutInt(to + 8, a + 2);
            MemoryUtil.memPutInt(to + 12, a + 2);
            MemoryUtil.memPutInt(to + 16, a + 3);
            MemoryUtil.memPutInt(to + 20, a);
            to += 24;
        }
    }
}
