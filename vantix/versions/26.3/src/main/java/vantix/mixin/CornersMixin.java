package vantix.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.draw.Corners;

/** Vertices that are written already are copied in one go. */
@Mixin(BufferBuilder.class)
public abstract class CornersMixin implements Corners, VertexConsumer {
    @Shadow @Final private ByteBufferBuilder buffer;
    @Shadow @Final private VertexFormat format;
    @Shadow @Final private int vertexSize;
    @Shadow private long vertexPointer;
    @Shadow private int vertices, elementsToFill;

    @Shadow private void ensureBuilding() {}

    @Shadow private void endLastVertex() {}

    @Override public long vantix$room(int corners) {
        ensureBuilding();
        endLastVertex();
        if (vertices + corners > 0xFFFFFF) throw new IllegalStateException("Too many vertices for one buffer");
        long to = buffer.reserve(corners * vertexSize);
        vertices += corners;
        vertexPointer = to + (long) (corners - 1) * vertexSize;
        elementsToFill = 0;
        return to;
    }

    @Override public void vantix$add(long from, int corners, int stride, Object of) {
        if (corners == 0) return;
        if (of == format) {
            MemoryUtil.memCopy(from, vantix$room(corners), (long) corners * stride);
            return;
        }
        // the other way round for the ones this format doesn't have: they're left out
        boolean model = of == DefaultVertexFormat.ENTITY;
        for (long p = from, end = from + (long) corners * stride; p < end; p += stride) {
            float x = MemoryUtil.memGetFloat(p), y = MemoryUtil.memGetFloat(p + 4), z = MemoryUtil.memGetFloat(p + 8), u = MemoryUtil.memGetFloat(p + 16), v = MemoryUtil.memGetFloat(p + 20);
            int c = MemoryUtil.memGetInt(p + 12), color = c & 0xFF00FF00 | c >> 16 & 0xFF | (c & 0xFF) << 16;
            if (model) addVertex(x, y, z, color, u, v, MemoryUtil.memGetInt(p + 24), MemoryUtil.memGetInt(p + 28),
                    MemoryUtil.memGetByte(p + 32) / 127f, MemoryUtil.memGetByte(p + 33) / 127f, MemoryUtil.memGetByte(p + 34) / 127f);
            else addVertex(x, y, z).setColor(color).setUv(u, v).setLight(MemoryUtil.memGetInt(p + 24));
        }
    }
}
