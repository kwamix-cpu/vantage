package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.client.gl.arena.staging.StagingBuffer;
import net.caffeinemc.mods.sodium.client.gl.array.GlVertexArray;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBuffer;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferMapFlags;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferMapping;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferStorageFlags;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferTarget;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferUsage;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlImmutableBuffer;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlMutableBuffer;
import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.gl.device.DrawCommandList;
import net.caffeinemc.mods.sodium.client.gl.device.MultiDrawBatch;
import net.caffeinemc.mods.sodium.client.gl.sync.GlFence;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlIndexType;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlPrimitiveType;
import net.caffeinemc.mods.sodium.client.gl.tessellation.GlTessellation;
import net.caffeinemc.mods.sodium.client.gl.tessellation.TessellationBinding;
import net.caffeinemc.mods.sodium.client.gl.util.EnumBitField;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Pointer;

import java.nio.ByteBuffer;

/** What Sodium asks of OpenGL, done with Vulkan. */
public final class SodiumList implements CommandList, DrawCommandList {
    public static final SodiumList ONE = new SodiumList();
    private static final int USES = GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_SRC | GpuBuffer.USAGE_COPY_DST;

    private SodiumList() {}

    /** A buffer of Sodium's that has one of ours. */
    public interface Has {
        @Nullable GpuBuffer vantix$buffer();

        void vantix$buffer(@Nullable GpuBuffer is);
    }

    static GpuBuffer of(GlBuffer b) {
        GpuBuffer out = ((Has) b).vantix$buffer();
        if (out == null) throw new IllegalStateException("A buffer of Sodium's has nothing in it");
        return out;
    }

    // memory

    @Override public GlMutableBuffer createMutableBuffer() { return new GlMutableBuffer(); }

    private static void empty(GlBuffer b) {
        GpuBuffer old = ((Has) b).vantix$buffer();
        if (old != null) old.close();
        ((Has) b).vantix$buffer(null);
    }

    @Override public void allocateStorage(GlMutableBuffer b, long size, GlBufferUsage usage) {
        empty(b);
        if (size > 0) ((Has) b).vantix$buffer(Gpu.now().createBuffer(() -> "Sodium", USES, size));
        b.setSize(size);
    }

    @Override public void uploadData(GlMutableBuffer b, ByteBuffer data, GlBufferUsage usage) {
        allocateStorage(b, data.remaining(), usage);
        if (data.hasRemaining()) Gpu.now().commands().write((Buffer) of(b), 0, data);
    }

    @Override public void uploadDataToOffset(GlMutableBuffer b, int at, long from, int size) { Gpu.now().commands().write((Buffer) of(b), at, MemoryUtil.memByteBuffer(from, size)); }

    @Override public void copyBufferSubData(GlBuffer from, GlBuffer to, long fromAt, long toAt, long size) {
        Gpu.now().commands().copyToBuffer(of(from).slice(fromAt, size), of(to).slice(toAt, size));
    }

    @Override public void deleteBuffer(GlBuffer b) {
        if (b.getActiveMapping() != null) unmap(b.getActiveMapping());
        empty(b);
        b.invalidateHandle();
    }

    /** Memory of our own that's sent when Sodium is done with it. Everything in the buffer is new then. */
    @Override public GlBufferMapping mapBuffer(GlBuffer b, long at, long size, EnumBitField<GlBufferMapFlags> how) {
        if (at != 0 || how.contains(GlBufferMapFlags.READ) || how.contains(GlBufferMapFlags.PERSISTENT)) throw never();
        GlBufferMapping out = new GlBufferMapping(b, MemoryUtil.memAlloc(Math.toIntExact(size)));
        b.setActiveMapping(out);
        return out;
    }

    @Override public void unmap(GlBufferMapping is) {
        if (is.isDisposed()) throw new IllegalStateException("Buffer mapping is already disposed");
        ByteBuffer data = is.getMemoryBuffer();
        Gpu.now().commands().write((Buffer) of(is.getBufferObject()), 0, data);
        is.getBufferObject().setActiveMapping(null);
        is.dispose();
        MemoryUtil.memFree(data);
    }

    // drawing

    /** What to draw. Its buffers can get other memory at any time, so that's only looked up when it's drawn. */
    private record Shape(GlPrimitiveType getPrimitiveType, GlBuffer corners, GlBuffer indices) implements GlTessellation {
        @Override public void delete(CommandList list) {}

        @Override public void bind(CommandList list) {}

        @Override public void unbind(CommandList list) {}
    }

    private @Nullable Shape shape;
    private long numbers;
    private int room;

    @Override public GlTessellation createTessellation(GlPrimitiveType kind, TessellationBinding[] parts) {
        if (kind != GlPrimitiveType.TRIANGLES) throw never();
        GlBuffer corners = null, indices = null;
        for (TessellationBinding p : parts) {
            if (p.target() == GlBufferTarget.ELEMENT_BUFFER) indices = p.buffer();
            else if (corners == null) corners = p.buffer();
            else throw never();
        }
        return new Shape(kind, corners, indices);
    }

    @Override public void deleteTessellation(GlTessellation is) {}

    @Override public DrawCommandList beginTessellating(GlTessellation is) {
        shape = (Shape) is;
        return this;
    }

    @Override public void multiDrawElementsBaseVertex(MultiDrawBatch all, GlIndexType type) {
        int n = all.size, shift = type == GlIndexType.UNSIGNED_INT ? 2 : 1;
        if (type == GlIndexType.UNSIGNED_BYTE) throw never();
        if (n <= 0) return;
        if (room < n) numbers = MemoryUtil.nmemReallocChecked(numbers, (room = n * 2) * 12L);
        for (int i = 0; i < n; i++) {
            long to = numbers + i * 12L;
            MemoryUtil.memPutInt(to, (int) (MemoryUtil.memGetAddress(all.pElementPointer + ((long) i << Pointer.POINTER_SHIFT)) >> shift));
            MemoryUtil.memPutInt(to + 4, MemoryUtil.memGetInt(all.pElementCount + i * 4L));
            MemoryUtil.memPutInt(to + 8, MemoryUtil.memGetInt(all.pBaseVertex + i * 4L));
        }
        SodiumProgram.draw(of(shape.corners), of(shape.indices), shift == 2 ? VertexFormat.IndexType.INT : VertexFormat.IndexType.SHORT, numbers, n);
    }

    @Override public void endTessellating() { shape = null; }

    @Override public void flush() {}

    @Override public void close() {}

    // only used by what Sodium does with the newest OpenGL, and it's told that this isn't there

    private static UnsupportedOperationException never() { return new UnsupportedOperationException("Sodium does something with OpenGL that's new to Vantix"); }

    @Override public GlImmutableBuffer createImmutableBuffer(long size, EnumBitField<GlBufferStorageFlags> how) { throw never(); }

    @Override public void flushMappedRange(GlBufferMapping is, int at, int size) { throw never(); }

    @Override public GlFence createFence() { throw never(); }

    @Override public void bindVertexArray(GlVertexArray is) { throw never(); }

    @Override public void unbindVertexArray() {}

    @Override public void deleteVertexArray(GlVertexArray is) { throw never(); }

    @Override public void bindBuffer(GlBufferTarget to, GlBuffer is) {}

    /** Data goes straight to where it belongs, there's memory on the way already. */
    public static final class Way implements StagingBuffer {
        @Override public void enqueueCopy(CommandList list, ByteBuffer data, GlBuffer to, long at) { Gpu.now().commands().write((Buffer) of(to), at, data); }

        @Override public void flush(CommandList list) {}

        @Override public void delete(CommandList list) {}

        @Override public void flip() {}

        /** The most for one frame. */
        @Override public long getUploadSizeLimit(long time) { return 24 << 20; }

        @Override public String toString() { return "Vantix"; }
    }
}
