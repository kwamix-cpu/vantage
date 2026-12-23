package vantix.vulkan;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import vantix.Vantix;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The pictures of mods that use OpenGL themselves, and those of the game as they see them. See {@link Gl}. */
final class GlImages {
    /** A texture by its number. What it's kept in may be a new one when a mod changes its size. */
    static final class Image {
        final int id;
        @Nullable Texture is;
        Pixels as = Pixels.game(0);
        /** The game or another part of it made this. */
        final boolean games;
        final Taste taste = new Taste();
        private final Map<Integer, View> views = new HashMap<>();

        Image(int id, @Nullable Texture is) {
            this.id = id;
            this.is = is;
            games = is != null;
            if (is != null) as = Pixels.game(is.kind);
        }
    }

    /** How shaders look at a texture, in OpenGL's numbers. */
    static final class Taste {
        int min = GL11C.GL_NEAREST_MIPMAP_LINEAR, mag = GL11C.GL_LINEAR, across = GL11C.GL_REPEAT, down = GL11C.GL_REPEAT, base = 0, last = 1000;
        float least = -1000, most = 1000, sharp = 1;
        private @Nullable Look look;

        void set(int what, float to) {
            switch (what) {
                case GL11C.GL_TEXTURE_MIN_FILTER -> min = (int) to;
                case GL11C.GL_TEXTURE_MAG_FILTER -> mag = (int) to;
                case GL11C.GL_TEXTURE_WRAP_S -> across = (int) to;
                case GL11C.GL_TEXTURE_WRAP_T -> down = (int) to;
                case GL12C.GL_TEXTURE_BASE_LEVEL -> base = (int) to;
                case GL12C.GL_TEXTURE_MAX_LEVEL -> last = (int) to;
                case GL12C.GL_TEXTURE_MIN_LOD -> least = to;
                case GL12C.GL_TEXTURE_MAX_LOD -> most = to;
                case 0x84FE /* anisotropy */ -> sharp = to;
                default -> {
                    return;
                }
            }
            look = null;
        }

        int get(int what) {
            return switch (what) {
                case GL11C.GL_TEXTURE_MIN_FILTER -> min;
                case GL11C.GL_TEXTURE_MAG_FILTER -> mag;
                case GL11C.GL_TEXTURE_WRAP_S -> across;
                case GL11C.GL_TEXTURE_WRAP_T -> down;
                case GL12C.GL_TEXTURE_BASE_LEVEL -> base;
                case GL12C.GL_TEXTURE_MAX_LEVEL -> last;
                case GL12C.GL_TEXTURE_MIN_LOD -> (int) least;
                case GL12C.GL_TEXTURE_MAX_LOD -> (int) most;
                case 0x84FE -> (int) sharp;
                default -> 0;
            };
        }
    }

    private final Gpu gpu;
    private final Commands commands;
    private final GlMemory memory;
    private final Int2ObjectOpenHashMap<Image> all = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<Taste> tastes = new Int2ObjectOpenHashMap<>();
    /** There are never many different ones, so they stay. */
    private final Map<List<Object>, Look> looks = new HashMap<>();
    int unit;
    final int[] bound = new int[Gl.UNITS], boundCube = new int[Gl.UNITS], looking = new int[Gl.UNITS];
    int store;
    /** For pictures on their way to the card, and back: how long a line is, what's left out and to what lines are rounded up. */
    private final int[] in = {0, 0, 0, 4}, out = {0, 0, 0, 4};
    /** Something was bound that the next thing the game draws mustn't take for its own. */
    boolean touched;

    GlImages(Gpu gpu, Commands commands, GlMemory memory) {
        this.gpu = gpu;
        this.commands = commands;
        this.memory = memory;
    }

    // which ones there are

    void add(Texture t) { all.put(t.glId(), new Image(t.glId(), t)); }

    void gone(Texture t) {
        Image i = all.get(t.glId());
        if (i != null && i.games && i.is == t) forget(i);
    }

    private void forget(Image i) {
        all.remove(i.id);
        i.views.values().forEach(View::close);
        i.views.clear();
    }

    @Nullable Image image(int id) { return id == 0 ? null : all.get(id); }

    Texture real(GpuTexture t) {
        Image i = t instanceof com.mojang.blaze3d.opengl.GlTexture g ? all.get(g.glId()) : null;
        if (i == null || i.is == null) throw new IllegalStateException("Texture " + t.getLabel() + " isn't one of the graphics card's");
        return i.is;
    }

    int make() {
        int id = Gl.number();
        all.put(id, new Image(id, null));
        return id;
    }

    void delete(int id) {
        Image i = image(id);
        if (i == null) return;
        for (int u = 0; u < Gl.UNITS; u++) {
            if (bound[u] == id) bound[u] = 0;
            if (boundCube[u] == id) boundCube[u] = 0;
        }
        forget(i);
        if (i.is != null) i.is.close();
    }

    void bind(int target, int id) {
        if (id != 0 && !all.containsKey(id)) all.put(id, new Image(id, null));
        if (cube(target)) boundCube[unit] = id;
        else if (target == GL11C.GL_TEXTURE_2D) {
            bound[unit] = id;
            touched |= id != 0;
            Image i = image(id);
            if (commands.busy() && i != null && i.is != null) commands.draws.swap(unit, view(i, 0));
        }
    }

    private static boolean cube(int target) { return target == 0x8513 || target >= 0x8515 && target <= 0x851A; }

    private @Nullable Image at(int target) { return image(target == 0x8D41 ? store : cube(target) ? boundCube[unit] : bound[unit]); }

    /** All of it from this size on, or only that size when it's one of the smaller ones to draw to. */
    View view(Image i, int mip) {
        Texture t = i.is;
        if (mip == 0) return gpu.whole(t);
        return i.views.computeIfAbsent(mip, m -> new View(gpu.card, gpu.work, gpu.targets, t, m, 1));
    }

    // how they're looked at

    int makeTaste() {
        int id = Gl.number();
        tastes.put(id, new Taste());
        return id;
    }

    void deleteTaste(int id) {
        tastes.remove(id);
        for (int u = 0; u < Gl.UNITS; u++) if (looking[u] == id) looking[u] = 0;
    }

    void taste(int id, int what, float to) {
        Taste t = tastes.get(id);
        if (t != null) t.set(what, to);
    }

    void param(int target, int what, float to) {
        Image i = at(target);
        if (i != null) i.taste.set(what, to);
    }

    int param(int target, int what) {
        Image i = at(target);
        return i == null ? 0 : i.taste.get(what);
    }

    /** What a shader reads from here. */
    @Nullable View seen(int unit, boolean cube) {
        Image i = image(cube ? boundCube[unit] : bound[unit]);
        return i == null || i.is == null || i.is.isClosed() ? null : view(i, 0);
    }

    Look look(int unit, boolean cube) {
        Taste own = tastes.get(looking[unit]);
        Image i = image(cube ? boundCube[unit] : bound[unit]);
        Taste t = own != null ? own : i == null ? new Taste() : i.taste;
        if (t.look != null) return t.look;
        boolean sizes = t.min >= GL11C.GL_NEAREST_MIPMAP_NEAREST;
        boolean near = t.min == GL11C.GL_NEAREST || t.min == GL11C.GL_NEAREST_MIPMAP_NEAREST || t.min == GL11C.GL_NEAREST_MIPMAP_LINEAR;
        int[] how = {near ? VK10.VK_FILTER_NEAREST : VK10.VK_FILTER_LINEAR, t.mag == GL11C.GL_NEAREST ? VK10.VK_FILTER_NEAREST : VK10.VK_FILTER_LINEAR,
                t.min == GL11C.GL_NEAREST_MIPMAP_LINEAR || t.min == GL11C.GL_LINEAR_MIPMAP_LINEAR ? VK10.VK_SAMPLER_MIPMAP_MODE_LINEAR : VK10.VK_SAMPLER_MIPMAP_MODE_NEAREST, edge(t.across), edge(t.down)};
        // a little more than nothing, or the card would never think of it as smaller
        float least = sizes ? Math.max(0, Math.max(t.least, own == null ? t.base : 0)) : 0, most = sizes ? Math.max(least, Math.min(t.most, own == null ? t.last : 1000)) : 0.25F;
        int sharp = Math.clamp((int) t.sharp, 1, gpu.getMaxSupportedAnisotropy());
        return t.look = looks.computeIfAbsent(List.of(how[0], how[1], how[2], how[3], how[4], least, most, sharp), k -> Look.of(gpu, how, least, most, sharp));
    }

    private static int edge(int how) {
        return switch (how) {
            case GL11C.GL_REPEAT -> VK10.VK_SAMPLER_ADDRESS_MODE_REPEAT;
            case GL14C.GL_MIRRORED_REPEAT -> VK10.VK_SAMPLER_ADDRESS_MODE_MIRRORED_REPEAT;
            case 0x812D /* border */ -> VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_BORDER;
            default -> VK10.VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
        };
    }

    // what's in them

    void store(int what, int to) {
        if (what >= 0x0CF2 && what <= 0x0CF5) in[what - 0x0CF2] = to;
        else if (what >= 0x0D02 && what <= 0x0D05) out[what - 0x0D02] = to;
    }

    int store(int what) { return what >= 0x0CF2 && what <= 0x0CF5 ? in[what - 0x0CF2] : what >= 0x0D02 && what <= 0x0D05 ? out[what - 0x0D02] : 0; }

    private static long line(int[] store, Pixels as, int width) {
        long line = (long) (store[0] > 0 ? store[0] : width) * as.bytes();
        return -Math.floorDiv(-line, store[3]) * store[3];
    }

    private static long skip(int[] store, Pixels as, long line) { return store[1] * line + (long) store[2] * as.bytes(); }

    /** Makes room for a picture, with as many smaller sizes as are asked for. */
    void room(int target, int inside, int mip, int width, int height, int mips) {
        Image i = at(target);
        Pixels.Kept k = Pixels.kept(inside);
        if (i == null) return;
        if (k == null) {
            Vantix.LOG.warn("A mod wants a texture of kind {}, which there isn't with Vulkan", Integer.toHexString(inside));
            return;
        }
        if (width <= 0 || height <= 0) return;
        Texture t = i.is;
        if (mip > 0) {
            if (t != null && mip >= t.getMipLevels() && !i.games) grow(i);
            return;
        }
        if (t != null && t.getWidth(0) == width && t.getHeight(0) == height && (t.kind == k.kind() || i.games) && t.getMipLevels() >= mips) return;
        if (i.games) {
            Vantix.LOG.warn("A mod makes {} another size, from {}x{} to {}x{}", t.getLabel(), t.getWidth(0), t.getHeight(0), width, height);
            return;
        }
        if (t != null) {
            i.views.values().forEach(View::close);
            i.views.clear();
            t.close();
        }
        int full = 32 - Integer.numberOfLeadingZeros(Math.max(width, height));
        i.as = k.as();
        // some say before how many sizes there will be
        i.is = make(cube(target), k, width, height, Math.min(full, i.taste.last < 1000 ? Math.max(mips, i.taste.last + 1) : mips));
    }

    private Texture make(boolean cube, Pixels.Kept k, int width, int height, int mips) {
        boolean far = k.kind() == VK10.VK_FORMAT_D32_SFLOAT, whole = k.kind() == VK10.VK_FORMAT_R8_SINT;
        int usage = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_RENDER_ATTACHMENT | (cube ? GpuTexture.USAGE_CUBEMAP_COMPATIBLE : 0);
        return new Texture(gpu.card, gpu.work, usage, "A mod's", far ? TextureFormat.DEPTH32 : whole ? TextureFormat.RED8I : TextureFormat.RGBA8, k.kind(), k.as().bytes(), width, height, cube ? 6 : 1, mips);
    }

    /** Makes it one with all the smaller sizes. */
    private void grow(Image i) {
        Texture t = i.is;
        int full = 32 - Integer.numberOfLeadingZeros(Math.max(t.getWidth(0), t.getHeight(0)));
        if (t.getMipLevels() >= full) return;
        Texture n = make(t.cube(), new Pixels.Kept(t.kind, i.as), t.getWidth(0), t.getHeight(0), full);
        for (int m = 0; m < t.sizes; m++) commands.copyTextureToTexture(t, n, m, 0, 0, 0, 0, t.getWidth(m), t.getHeight(m));
        i.views.values().forEach(View::close);
        i.views.clear();
        t.close();
        i.is = n;
    }

    void put(int target, int mip, int x, int y, int width, int height, int format, int type, long from) {
        Image i = at(target);
        boolean own = memory.unpack != 0;
        if (i == null || i.is == null || from == 0 && !own || mip >= i.is.sizes || width <= 0 || height <= 0) return;
        Pixels as = Pixels.of(format, type);
        Texture t = i.is;
        if (as == null || x < 0 || y < 0 || x + width > t.getWidth(mip) || y + height > t.getHeight(mip)) {
            Vantix.LOG.warn("A mod puts something into a texture that can't be: {} {}, {}x{} at {} {}", Integer.toHexString(format), Integer.toHexString(type), width, height, x, y);
            return;
        }
        if (own) {
            Buffer b = memory.read(memory.unpack);
            if (b == null) return;
            from += b.at;
        }
        long line = line(in, as, width);
        from += skip(in, as, line);
        int layer = target >= 0x8515 && target <= 0x851A ? target - 0x8515 : 0;
        if (as.same(i.as)) {
            commands.write(t, from, line, t.bytes, mip, layer, x, y, width, height);
            return;
        }
        long turned = MemoryUtil.nmemAllocChecked((long) width * height * t.bytes);
        try {
            Pixels.turn(from, line, as, turned, (long) width * t.bytes, i.as, width, height);
            commands.write(t, turned, (long) width * t.bytes, t.bytes, mip, layer, x, y, width, height);
        } finally {
            MemoryUtil.nmemFree(turned);
        }
    }

    void get(int target, int mip, int format, int type, long to) {
        Image i = at(target);
        if (i != null && i.is != null && mip < i.is.sizes) get(i, mip, 0, 0, i.is.getWidth(mip), i.is.getHeight(mip), format, type, to);
    }

    /** Reads a part of it into the game's memory, or into a buffer once somebody looks at what's in there. */
    void get(Image i, int mip, int x, int y, int width, int height, int format, int type, long to) {
        Pixels as = Pixels.of(format == GL33C.GL_DEPTH_STENCIL ? GL11C.GL_DEPTH_COMPONENT : format, type);
        Texture t = i.is;
        int left = Math.max(x, 0), bottom = Math.max(y, 0), right = Math.min(x + width, t.getWidth(mip)), top = Math.min(y + height, t.getHeight(mip));
        if (as == null || right <= left || top <= bottom || to == 0 && memory.pack == 0) return;
        long line = line(out, as, width), start = skip(out, as, line) + (bottom - y) * line + (long) (left - x) * as.bytes();
        Buffer mine = memory.pack == 0 ? null : memory.get(memory.pack);
        if (memory.pack != 0 && (mine == null || mine.at == 0)) return;
        Buffer read = commands.read(t, mip, left, bottom, right - left, top - bottom);
        long number = gpu.work.now, at = (mine == null ? 0 : mine.at) + to + start;
        Pixels kept = i.as;
        int bytes = t.bytes;
        Runnable then = () -> {
            commands.finish(number);
            Pixels.turn(read.at, (long) (right - left) * bytes, kept, at, line, as, right - left, top - bottom);
            read.close();
        };
        if (mine == null) then.run();
        else {
            Runnable before = mine.coming;
            mine.coming = before == null ? then : () -> {
                before.run();
                then.run();
            };
        }
    }

    void shrink(int target) {
        Image i = at(target);
        if (i == null || i.is == null) return;
        if (!i.games) grow(i);
        commands.shrink(i.is);
    }

    int size(int target, int mip, int what) {
        Image i = at(target);
        if (i == null || i.is == null || mip >= i.is.getMipLevels()) return 0;
        return switch (what) {
            case GL11C.GL_TEXTURE_WIDTH -> i.is.getWidth(mip);
            case GL11C.GL_TEXTURE_HEIGHT -> i.is.getHeight(mip);
            case GL11C.GL_TEXTURE_INTERNAL_FORMAT -> i.is.depth() ? 0x81A7 : GL11C.GL_RGBA8;
            default -> 0;
        };
    }
}
