package vantix.draw;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlBuffer;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Small writes to the graphics card, one or more for every mob, item and menu. The game goes through a few checks and makes
 * a few objects for each. Where the card shares its memory, the place to write to is known already.
 */
public final class Small implements GpuBuffer.MappedView {
    private static final Small ONE = new Small();

    private ByteBuffer place;

    private Small() {}

    /** A place to write to, or null when that has to go the usual way. What's written is seen at once, see CoherentMixin. */
    public static GpuBuffer.MappedView write(GpuBufferSlice into) {
        if (!(into.buffer() instanceof GlBuffer buffer) || buffer.persistentBuffer == null || buffer.isClosed()) return null;
        ONE.place = MemoryUtil.memSlice(buffer.persistentBuffer, (int) into.offset(), (int) into.length());
        return ONE;
    }

    @Override public ByteBuffer data() { return place; }

    @Override public void close() {}
}
