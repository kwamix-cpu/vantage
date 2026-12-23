package vantix.draw;

import com.mojang.renderpearl.backend.opengl.GlBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * Small writes to the graphics card. OpenGL without shared memory, as on a Mac, stops for a moment each time a piece of it
 * is opened and closed again. Handing over a few numbers doesn't.
 */
public final class Small {
    private Small() {}

    private static final int MOST = 1 << 14;
    private static final ByteBuffer DESK = MemoryUtil.memAlloc(MOST);
    private static GpuBufferSlice busy;
    private static final Runnable SEND = () -> {
        GpuBufferSlice into = busy;
        busy = null;
        GlBuffer.Direct buffer = (GlBuffer.Direct) into.buffer();
        buffer.dsa.bufferSubData(buffer.handle(), into.offset(), DESK.position(0).limit((int) into.length()), buffer.usage());
    };

    /** A place to write to, or null when the usual way is fine. */
    public static GpuBufferSlice.MappedView write(GpuBufferSlice into) {
        if (busy != null || into.length() > MOST || !(into.buffer() instanceof GlBuffer.Direct buffer) || buffer.canPersistentMap || buffer.isClosed()) return null;
        busy = into;
        return new GpuBufferSlice.MappedView(into, MemoryUtil.memSlice(DESK.clear(), 0, (int) into.length()), SEND);
    }

    public static GpuBufferSlice.MappedView open(GpuBufferSlice into) {
        GpuBufferSlice.MappedView small = write(into);
        return small != null ? small : into.map(false, true);
    }
}
