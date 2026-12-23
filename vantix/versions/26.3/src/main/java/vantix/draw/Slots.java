package vantix.draw;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * A few numbers for the graphics card that change every picture. Overwriting them makes it stop, or the game wait, until
 * the picture that still uses them is done; here each change goes to a place that nothing uses any more.
 */
public final class Slots implements AutoCloseable {
    private static final int COUNT = 8;

    private final @Nullable GpuBuffer[] places = new GpuBuffer[COUNT];
    /** The picture each place was last used for. */
    private final long[] left = new long[COUNT];
    private final String name;
    private final int size;
    private int at;
    private boolean used;

    public Slots(String name, int size) {
        this.name = name;
        this.size = size;
        Arrays.fill(left, -Frames.DONE);
    }

    /** Writes to a free place, or gives null when there is none and the game has to do it its own way. */
    public @Nullable GpuBuffer write(ByteBuffer data) {
        if (used) left[at] = Frames.now();
        used = false;
        int next = (at + 1) % COUNT;
        if (Frames.now() - left[next] < Frames.DONE) return null;
        GpuBuffer to = places[next];
        if (to == null) places[next] = to = RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, size);
        try (GpuBufferSlice.MappedView view = to.map(false, true)) {
            view.data().put(0, data, data.position(), data.remaining());
        }
        at = next;
        used = true;
        return to;
    }

    @Override
    public void close() {
        for (int i = 0; i < COUNT; i++) {
            if (places[i] != null) places[i].close();
            places[i] = null;
        }
        used = false;
    }
}
