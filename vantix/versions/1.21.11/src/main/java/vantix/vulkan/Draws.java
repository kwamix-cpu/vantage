package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.EXTMultiDraw;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;

/** What's set for the next draw, and what of it the card already knows. */
final class Draws {
    private static final int VIEWPORT = 24, MOST = 64;

    private final Gpu gpu;
    private final Commands commands;
    private final Work work;
    /** For a few numbers on their way to the driver. */
    private final long some = MemoryUtil.nmemAlloc(512);

    // what the game set, by the numbers of the names
    private GpuBufferSlice[] buffers = new GpuBufferSlice[64];
    private View[] views = new View[64];
    private Look[] looks = new Look[64];
    private int most;
    private @Nullable Pipe pipe;
    private @Nullable Buffer corners, indices;
    private int indexKind;
    private int width, height;
    private int x, y, w, h;
    private boolean changed;

    // what the card knows
    private long bound, boundCorners, boundIndices;
    private int boundIndexKind = -1;
    private long[] things = new long[MOST * Sets.EACH];
    private int[] moved = new int[MOST];
    private Pipe.@Nullable Shape shape;
    private long set;
    private int[] scissor = new int[4];
    private int seenWidth, seenHeight;
    private boolean nothing;

    Draws(Gpu gpu, Commands commands, Work work) {
        this.gpu = gpu;
        this.commands = commands;
        this.work = work;
        forget();
    }

    /** A new load knows nothing. */
    void forget() {
        bound = boundCorners = boundIndices = set = 0;
        boundIndexKind = -1;
        shape = null;
        scissor[2] = -1;
        seenWidth = -1;
        nothing = false;
        changed = true;
    }

    /** The game starts to draw to something, with nothing set. */
    void start(int width, int height) {
        Arrays.fill(buffers, 0, most, null);
        Arrays.fill(views, 0, most, null);
        Arrays.fill(looks, 0, most, null);
        most = 0;
        pipe = null;
        corners = indices = null;
        this.width = width;
        this.height = height;
        whole();
        changed = true;
    }

    void pipe(Pipe p) {
        pipe = p;
        changed = true;
    }

    /** The texture that's read as this one of all the shader has, as it was numbered with OpenGL. */
    void swap(int which, View view) {
        List<String> names = pipe == null || pipe.about == null ? List.of() : pipe.about.getSamplers();
        if (which >= names.size()) return;
        int i = Names.of(names.get(which));
        texture(names.get(which), view, i < most ? looks[i] : null);
    }

    void whole() { area(0, 0, width, height); }

    void area(int x, int y, int w, int h) {
        // Vulkan doesn't take what's outside
        int right = Math.min(x + w, width), top = Math.min(y + h, height);
        this.x = Math.clamp(x, 0, width);
        this.y = Math.clamp(y, 0, height);
        this.w = Math.max(0, right - this.x);
        this.h = Math.max(0, top - this.y);
    }

    void pipe(RenderPipeline p) {
        if (pipe != null && pipe.about == p) return;
        pipe = gpu.pipe(p);
        changed = true;
    }

    private void room(int i) {
        if (i >= buffers.length) {
            int n = i * 2;
            buffers = Arrays.copyOf(buffers, n);
            views = Arrays.copyOf(views, n);
            looks = Arrays.copyOf(looks, n);
        }
        if (i >= most) most = i + 1;
    }

    void buffer(String name, GpuBufferSlice part) {
        int i = Names.of(name);
        room(i);
        buffers[i] = part;
        changed = true;
    }

    void texture(String name, @Nullable View view, @Nullable Look look) {
        int i = Names.of(name);
        room(i);
        if (views[i] == view && looks[i] == look) return;
        views[i] = view;
        looks[i] = look;
        changed = true;
    }

    void corners(@Nullable GpuBuffer b) { corners = (Buffer) b; }

    void indices(@Nullable GpuBuffer b, VertexFormat.IndexType type) {
        indices = (Buffer) b;
        indexKind = type == VertexFormat.IndexType.INT ? VK10.VK_INDEX_TYPE_UINT32 : VK10.VK_INDEX_TYPE_UINT16;
    }

    /** Tells the card everything it needs for a draw. False when it can't be drawn. */
    private boolean ready(boolean indexed) {
        Pipe p = pipe;
        if (p == null || !p.valid) return false;
        if (p.stride > 0 && corners == null || indexed && indices == null) return false;
        boolean other = shape != p.shape;
        if (changed) {
            Pipe.Shape s = p.shape;
            boolean same = !other && set != 0, put = !same;
            int n = 0;
            for (int i = 0; i < s.size; i++) {
                int name = s.names[i], at = i * Sets.EACH;
                long what, one = 0, two = 0;
                switch (s.kinds[i]) {
                    case VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER -> {
                        View v = name < most ? views[name] : null;
                        Look l = name < most ? looks[name] : null;
                        if (v == null || l == null || v.isClosed()) {
                            v = gpu.blank();
                            l = gpu.plain();
                        }
                        commands.see(v.of);
                        what = v.handle;
                        one = l.handle;
                        two = v.of.layout;
                    }
                    case VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER -> {
                        GpuBufferSlice b = name < most ? buffers[name] : null;
                        Buffer of = b == null || b.buffer().isClosed() ? gpu.nothing() : (Buffer) b.buffer();
                        of.used = work.now;
                        what = of.view(s.texels[i]);
                    }
                    default -> {
                        GpuBufferSlice b = name < most ? buffers[name] : null;
                        if (b == null || b.buffer().isClosed()) b = gpu.zeros();
                        Buffer of = (Buffer) b.buffer();
                        of.used = work.now;
                        what = of.place;
                        one = Math.min(b.length(), gpu.card.uniformRange);
                        if (s.kinds[i] == VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER_DYNAMIC) {
                            int from = (int) b.offset();
                            put |= moved[n] != from;
                            moved[n++] = from;
                        } else two = b.offset();
                    }
                }
                same &= things[at] == what && things[at + 1] == one && things[at + 2] == two;
                things[at] = what;
                things[at + 1] = one;
                things[at + 2] = two;
            }
            commands.begin();
            VkCommandBuffer to = work.main();
            long way = p.get(commands.color.of.kind, commands.depth == null ? 0 : commands.depth.of.kind);
            if (way != bound) VK10.vkCmdBindPipeline(to, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, bound = way);
            if (s.size > 0) {
                if (!same) set = work.sets().get(s, things);
                if (!same || put) {
                    MemoryUtil.memPutLong(some, set);
                    for (int i = 0; i < n; i++) MemoryUtil.memPutInt(some + 8 + i * 4L, moved[i]);
                    VK10.nvkCmdBindDescriptorSets(to, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, s.pipes, 0, 1, some, n, some + 8);
                }
            }
            shape = s;
            changed = false;
        } else commands.begin();

        VkCommandBuffer to = work.main();
        if (seenWidth != width || seenHeight != height) {
            MemoryUtil.memPutFloat(some, 0);
            MemoryUtil.memPutFloat(some + 4, 0);
            MemoryUtil.memPutFloat(some + 8, seenWidth = width);
            MemoryUtil.memPutFloat(some + 12, seenHeight = height);
            MemoryUtil.memPutFloat(some + 16, 0);
            MemoryUtil.memPutFloat(some + VIEWPORT - 4, 1);
            VK10.nvkCmdSetViewport(to, 0, 1, some);
        }
        if (scissor[0] != x || scissor[1] != y || scissor[2] != w || scissor[3] != h) {
            MemoryUtil.memPutInt(some, scissor[0] = x);
            MemoryUtil.memPutInt(some + 4, scissor[1] = y);
            MemoryUtil.memPutInt(some + 8, scissor[2] = w);
            MemoryUtil.memPutInt(some + 12, scissor[3] = h);
            VK10.nvkCmdSetScissor(to, 0, 1, some);
        }
        if (corners != null) {
            corners.used = work.now;
            if (boundCorners != corners.place) {
                MemoryUtil.memPutLong(some, boundCorners = corners.place);
                MemoryUtil.memPutLong(some + 8, 0);
                VK10.nvkCmdBindVertexBuffers(to, 0, 1, some, some + 8);
            }
        }
        if (!nothing) {
            Buffer empty = gpu.nothing();
            empty.used = work.now;
            MemoryUtil.memPutLong(some, empty.place);
            MemoryUtil.memPutLong(some + 8, 0);
            VK10.nvkCmdBindVertexBuffers(to, 1, 1, some, some + 8);
            nothing = true;
        }
        if (indexed) indices(to, indices, indexKind);
        return true;
    }

    private void indices(VkCommandBuffer to, Buffer b, int kind) {
        b.used = work.now;
        if (boundIndices == b.place && boundIndexKind == kind) return;
        VK10.vkCmdBindIndexBuffer(to, boundIndices = b.place, 0, boundIndexKind = kind);
    }

    /** Draws with a part of the picture as the whole, and corners from these buffers: which one, and where it starts. */
    void draw(int left, int bottom, int wide, int high, Buffer[] from, long[] starts, int corner, int first, int count, int copies, boolean indexed) {
        if (!ready(indexed)) return;
        VkCommandBuffer to = work.main();
        MemoryUtil.memPutFloat(some, left);
        MemoryUtil.memPutFloat(some + 4, bottom);
        MemoryUtil.memPutFloat(some + 8, wide);
        MemoryUtil.memPutFloat(some + 12, high);
        MemoryUtil.memPutFloat(some + 16, 0);
        MemoryUtil.memPutFloat(some + VIEWPORT - 4, 1);
        VK10.nvkCmdSetViewport(to, 0, 1, some);
        seenWidth = -1;
        for (int i = 0; i < from.length; i++) {
            from[i].used = work.now;
            MemoryUtil.memPutLong(some, from[i].place);
            MemoryUtil.memPutLong(some + 8, starts[i]);
            VK10.nvkCmdBindVertexBuffers(to, 2 + i, 1, some, some + 8);
        }
        if (pipe.fan && !indexed) fan(first, count);
        else if (indexed) VK10.vkCmdDrawIndexed(to, count, copies, first, corner, 0);
        else VK10.vkCmdDraw(to, count, copies, first, 0);
    }

    void draw(int first, int count) {
        if (!ready(false)) return;
        if (pipe.fan) fan(first, count);
        else VK10.vkCmdDraw(work.main(), count, 1, first, 0);
    }

    void draw(int corner, int first, int count, int copies) {
        if (ready(true)) VK10.vkCmdDrawIndexed(work.main(), count, copies, first, corner, 0);
    }

    /** Three numbers for each: the first index, how many, and the first corner. */
    void many(long numbers, int count) {
        if (!ready(true)) return;
        VkCommandBuffer to = work.main();
        if (gpu.card.manyDraws) {
            for (int i = 0; i < count; i += gpu.card.maxDraws) EXTMultiDraw.nvkCmdDrawMultiIndexedEXT(to, Math.min(count - i, gpu.card.maxDraws), numbers + i * 12L, 1, 0, 12, 0);
        } else {
            for (long at = numbers, end = numbers + count * 12L; at < end; at += 12) VK10.vkCmdDrawIndexed(to, MemoryUtil.memGetInt(at + 4), 1, MemoryUtil.memGetInt(at), MemoryUtil.memGetInt(at + 8), 0);
        }
    }

    private @Nullable Buffer fans;
    private int fanned;

    private void fan(int first, int count) {
        if (count < 3) return;
        if (fanned < count) {
            if (fans != null) fans.close();
            fanned = Math.max(64, count * 2);
            ByteBuffer all = ByteBuffer.allocateDirect((fanned - 2) * 12).order(ByteOrder.nativeOrder());
            for (int i = 1; i < fanned - 1; i++) all.putInt(0).putInt(i).putInt(i + 1);
            fans = gpu.filled(GpuBuffer.USAGE_INDEX, all.flip());
        }
        indices(work.main(), fans, VK10.VK_INDEX_TYPE_UINT32);
        VK10.vkCmdDrawIndexed(work.main(), (count - 2) * 3, 1, 0, first, 0);
    }
}
