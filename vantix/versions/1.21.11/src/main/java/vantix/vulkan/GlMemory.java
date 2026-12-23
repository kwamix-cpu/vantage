package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.system.MemoryUtil;

/** The buffers of mods that use OpenGL themselves, and those of the game as they see them. See {@link Gl}. */
final class GlMemory {
    /** One by its number. New data mostly means new memory, so that nobody has to wait. */
    private static final class Place {
        @Nullable Buffer is;
        boolean games;
        /** Where a mod writes to while the card can't share it, and which part that is. */
        long copy, from, length;
        boolean writes;
    }

    private static final int ANY = GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER | GpuBuffer.USAGE_COPY_SRC | GpuBuffer.USAGE_COPY_DST;

    private final Gpu gpu;
    private final Commands commands;
    private final Int2ObjectOpenHashMap<Place> all = new Int2ObjectOpenHashMap<>();
    int corners, unpack, pack;
    /** The one with the numbers of corners belongs to how corners are read. */
    private final Gl gl;
    private final Int2IntOpenHashMap others = new Int2IntOpenHashMap();
    /** For blocks of numbers in shaders: which one, from where and how much. */
    final int[] blocks = new int[36];
    final long[] starts = new long[36], sizes = new long[36];

    GlMemory(Gl gl, Gpu gpu, Commands commands) {
        this.gl = gl;
        this.gpu = gpu;
        this.commands = commands;
    }

    void add(Buffer b) {
        Place p = new Place();
        p.is = b;
        p.games = true;
        all.put(b.id(), p);
    }

    void gone(Buffer b) {
        Place p = all.get(b.id());
        if (p != null && p.is == b) all.remove(b.id());
    }

    int make() {
        int id = Gl.number();
        all.put(id, new Place());
        return id;
    }

    void delete(int id) {
        Place p = id == 0 ? null : all.remove(id);
        if (p == null) return;
        if (corners == id) corners = 0;
        if (unpack == id) unpack = 0;
        if (pack == id) pack = 0;
        MemoryUtil.nmemFree(p.copy);
        if (p.is != null) p.is.close();
    }

    @Nullable Buffer get(int id) {
        Place p = id == 0 ? null : all.get(id);
        return p == null ? null : p.is;
    }

    /** One the game reads from now, with everything in it that was to come. */
    @Nullable Buffer read(int id) {
        Buffer b = get(id);
        if (b == null || b.at == 0) return null;
        b.arrive();
        if (b.written > gpu.work.done) commands.finish(b.written);
        return b;
    }

    void bind(int target, int id) {
        if (id != 0 && !all.containsKey(id)) all.put(id, new Place());
        switch (target) {
            case GL15C.GL_ARRAY_BUFFER -> corners = id;
            case GL15C.GL_ELEMENT_ARRAY_BUFFER -> gl.indices(id);
            case GL21C.GL_PIXEL_UNPACK_BUFFER -> unpack = id;
            case GL21C.GL_PIXEL_PACK_BUFFER -> pack = id;
            default -> others.put(target, id);
        }
    }

    int at(int target) {
        return switch (target) {
            case GL15C.GL_ARRAY_BUFFER -> corners;
            case GL15C.GL_ELEMENT_ARRAY_BUFFER -> gl.indices();
            case GL21C.GL_PIXEL_UNPACK_BUFFER -> unpack;
            case GL21C.GL_PIXEL_PACK_BUFFER -> pack;
            default -> others.get(target);
        };
    }

    void part(int target, int which, int id, long from, long size) {
        bind(target, id);
        if (target != GL31C.GL_UNIFORM_BUFFER || which >= blocks.length) return;
        blocks[which] = id;
        starts[which] = from;
        sizes[which] = size;
    }

    private @Nullable Place place(int target) {
        int id = at(target);
        return id == 0 ? null : all.get(id);
    }

    void fill(int target, long size, long data, int hint) {
        Place p = place(target);
        if (p == null || size < 0) return;
        if (!p.games && (p.is == null || p.is.size() != size || !p.is.idle())) {
            if (p.is != null) p.is.close();
            boolean picture = target == GL21C.GL_PIXEL_PACK_BUFFER || target == GL21C.GL_PIXEL_UNPACK_BUFFER;
            // the last of three hints for each is that it's copied, the one in the middle that it's read
            int how = picture || (hint & 3) == 1 ? GpuBuffer.USAGE_MAP_READ : hint >= GL15C.GL_STATIC_DRAW && hint < GL15C.GL_DYNAMIC_DRAW ? 0 : GpuBuffer.USAGE_MAP_WRITE;
            p.is = new Buffer(gpu.card, gpu.work, ANY | how, Math.max(size, 4), false);
        }
        if (data != 0) put(p, 0, size, data);
    }

    void put(int target, long at, long size, long data) {
        Place p = place(target);
        if (p != null && p.is != null) put(p, at, size, data);
    }

    private void put(Place p, long at, long size, long data) {
        size = Math.min(size, p.is.size() - at);
        for (long done = 0; done < size; done += 1 << 30) commands.write(p.is, at + done, MemoryUtil.memByteBuffer(data + done, (int) Math.min(size - done, 1 << 30)));
    }

    void get(int target, long at, long size, long to) {
        Buffer b = read(at(target));
        if (b != null) MemoryUtil.memCopy(b.at + at, to, Math.min(size, b.size() - at));
    }

    long map(int target, long from, long length, int access) {
        Place p = place(target);
        if (p == null || p.is == null) return 0;
        if (length < 0) length = p.is.size() - from;
        boolean reads = (access & GL30C.GL_MAP_READ_BIT) != 0, shared = p.is.at != 0 && (p.is.usage() & (GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_MAP_WRITE)) != 0;
        p.from = from;
        p.length = length;
        p.writes = (access & GL30C.GL_MAP_WRITE_BIT) != 0;
        if (reads && shared) return read(at(target)).at + from;
        if (shared && (p.is.idle() || (access & GL30C.GL_MAP_UNSYNCHRONIZED_BIT) != 0)) return p.is.at + from;
        p.copy = MemoryUtil.nmemReallocChecked(p.copy, Math.max(length, 4));
        // what isn't written over has to stay
        if (shared && (access & (GL30C.GL_MAP_INVALIDATE_RANGE_BIT | GL30C.GL_MAP_INVALIDATE_BUFFER_BIT)) == 0) MemoryUtil.memCopy(p.is.at + from, p.copy, length);
        return p.copy;
    }

    void unmap(int target) {
        Place p = place(target);
        if (p == null || p.copy == 0) return;
        if (p.is != null && p.writes) put(p, p.from, p.length, p.copy);
        MemoryUtil.nmemFree(p.copy);
        p.copy = 0;
    }

    void copy(int from, int to, long a, long b, long size) {
        Buffer x = get(at(from)), y = get(at(to));
        if (x != null && y != null && !commands.busy()) commands.copyToBuffer(x.slice(a, size), y.slice(b, size));
    }

    int size(int target) {
        Buffer b = get(at(target));
        return b == null ? 0 : (int) b.size();
    }
}
