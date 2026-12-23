package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayDeque;

/** Room for a few numbers that shaders read once, also while something is drawn. */
final class Numbers {
    private static final int SIZE = 256 << 10;
    private final Card card;
    private final Work work;
    private final int step;
    private final ArrayDeque<Buffer> full = new ArrayDeque<>();
    private @Nullable Buffer now;
    private int at;

    Numbers(Card card, Work work, int step) {
        this.card = card;
        this.work = work;
        this.step = step;
    }

    GpuBufferSlice put(long from, int size) {
        if (now == null || at + size > SIZE) {
            if (now != null) full.add(now);
            Buffer first = full.peek();
            // what wasn't drawn with in the end counts as used now, that's never too early
            now = first != null && first.used <= work.done ? full.poll() : new Buffer(card, work, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SIZE, false);
            at = 0;
        }
        MemoryUtil.memCopy(from, now.at + at, size);
        now.used = work.now;
        GpuBufferSlice out = now.slice(at, size);
        at = at + size + step - 1 & -step;
        return out;
    }

    void close() {
        if (now != null) now.close();
        full.forEach(Buffer::close);
        full.clear();
        now = null;
    }
}
