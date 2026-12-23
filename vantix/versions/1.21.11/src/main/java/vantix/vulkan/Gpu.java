package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import vantix.vk.KeptPipelines;
import vantix.vk.NoGl;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** The graphics card with Vulkan, for versions of the game that only know OpenGL. */
public final class Gpu implements GpuDevice {
    /** The one that was opened before the window, or null with OpenGL. */
    private static @Nullable Card opened;
    private static @Nullable Gpu now;

    final Card card;
    final Work work;
    final Targets targets;
    final Screen screen;
    private final Commands commands;
    private final Numbers numbers;
    final Gl gl;
    private final KeptPipelines kept = new KeptPipelines();
    private final ShaderSource shaders;
    private final Map<Pipe.Source, String> read = new ConcurrentHashMap<>();
    private final Map<RenderPipeline, CompletableFuture<Pipe>> pipes = new IdentityHashMap<>();
    /** The shaders are read again, and the game is about to ask for all it has. */
    private boolean reading;
    private @Nullable GpuBuffer nothing;
    private @Nullable GpuBufferSlice zeros;
    private @Nullable View blank;
    private @Nullable Look plain;

    private Gpu(Card card, long window, ShaderSource shaders) {
        this.card = card;
        this.shaders = shaders;
        long surface = card.surface(window);
        if (!card.shows(surface)) throw new IllegalStateException(card.name + " can't show this window");
        kept.open(card.device);
        work = new Work(card);
        targets = new Targets(card, work);
        screen = new Screen(card, work, window, surface);
        commands = new Commands(this, work, targets);
        numbers = new Numbers(card, work, card.uniformStep);
        gl = new Gl(this, commands);
    }

    // starting

    /** Opens the graphics card, before there's a window. Says why when that doesn't work. */
    public static @Nullable String open() {
        try {
            opened = Card.open();
            return null;
        } catch (Card.Unable | RuntimeException | LinkageError e) {
            return String.valueOf(e.getMessage() == null ? e : e.getMessage());
        }
    }

    /** Tries it out and closes it again. Says why when it doesn't work. */
    public static @Nullable String fits() {
        String not = open();
        shut();
        return not;
    }

    /** It's OpenGL after all, and there's no window yet. */
    public static void shut() {
        if (opened != null) opened.close();
        opened = null;
    }

    /** Whether the card that was opened is the graphics part of a processor. */
    public static boolean slower() { return opened != null && opened.integrated; }

    public static String name() { return opened == null ? "OpenGL" : opened.name; }

    /** Whether the window about to be made is for Vulkan. */
    public static boolean chosen() { return opened != null; }

    public static GpuDevice start(long window, ShaderSource shaders) {
        Card card = opened;
        now = new Gpu(card, window, shaders);
        NoGl.start(card.vendor, card.name, card.driver, card.maxTexture, now.gl::function);
        return now;
    }

    /** In place of just making the one for OpenGL. See {@link vantix.Fitting}. */
    public static GpuDevice device(long window, int level, boolean now, ShaderSource shaders, boolean labels) {
        return chosen() ? start(window, shaders) : new GlDevice(window, level, now, shaders, labels);
    }

    /** The one that's used, or null with OpenGL. */
    public static @Nullable Gpu now() { return now; }

    public void vsync(boolean on) { screen.vsync(on); }

    /** The frame is over: gives it to the card and to the window. */
    public void flip() { screen.flip(commands); }

    // what draws need when the game leaves something out

    Buffer nothing() {
        if (nothing == null) nothing = filled(GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER, ByteBuffer.allocateDirect(1 << 16));
        return (Buffer) nothing;
    }

    GpuBufferSlice zeros() {
        if (zeros == null) zeros = nothing().slice(0, Math.min(1 << 16, card.uniformRange));
        return zeros;
    }

    View blank() {
        if (blank == null) blank = whole((Texture) createTexture("Nothing", GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, TextureFormat.RGBA8, 1, 1, 1, 1));
        return blank;
    }

    Look plain() {
        if (plain == null) plain = (Look) createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
        return plain;
    }

    /** A view of all of it, to draw to when the game only gives the texture. It's kept with the texture. */
    View whole(Texture t) {
        if (t.whole == null) t.whole = new View(card, work, targets, t, 0, t.getMipLevels());
        return t.whole;
    }

    /** What's drawn next has this picture in place of its first one. */
    public void swap(GpuTexture picture) { if (commands.busy()) commands.draws.swap(0, whole(real(picture))); }

    /** The one that's really on the card, for those that mods make themselves with OpenGL. */
    Texture real(GpuTexture t) { return t instanceof Texture is ? is : gl.real(t); }

    // making things

    @Override public CommandEncoder createCommandEncoder() { return commands; }

    @Override public GpuSampler createSampler(AddressMode across, AddressMode down, FilterMode min, FilterMode mag, int anisotropy, OptionalDouble most) {
        if (anisotropy < 1 || anisotropy > getMaxSupportedAnisotropy()) throw new IllegalArgumentException("maxAnisotropy out of range; must be >= 1 and <= " + getMaxSupportedAnisotropy() + ", but was " + anisotropy);
        return new Look(card, work, across, down, min, mag, anisotropy, most);
    }

    @Override public GpuTexture createTexture(@Nullable Supplier<String> label, int usage, TextureFormat format, int width, int height, int layers, int mips) {
        return createTexture(label == null ? null : label.get(), usage, format, width, height, layers, mips);
    }

    @Override public GpuTexture createTexture(@Nullable String label, int usage, TextureFormat format, int width, int height, int layers, int mips) {
        if (mips < 1) throw new IllegalArgumentException("mipLevels must be at least 1");
        if (layers < 1) throw new IllegalArgumentException("depthOrLayers must be at least 1");
        if ((usage & GpuTexture.USAGE_CUBEMAP_COMPATIBLE) != 0) {
            if (width != height) throw new IllegalArgumentException("Cubemap compatible textures must be square, but size is " + width + "x" + height);
            if (layers != 6) throw new IllegalArgumentException("Cubemap compatible textures must have 6 layers, was " + layers);
        } else if (layers > 1) throw new UnsupportedOperationException("Array or 3D textures are not yet supported");
        Texture t = new Texture(card, work, usage, label == null ? "Texture" : label, format, width, height, layers, mips);
        gl.add(t);
        return t;
    }

    @Override public GpuTextureView createTextureView(GpuTexture texture) { return createTextureView(texture, 0, texture.getMipLevels()); }

    @Override public GpuTextureView createTextureView(GpuTexture texture, int mip, int mips) {
        if (texture.isClosed()) throw new IllegalArgumentException("Can't create texture view with closed texture");
        if (mip < 0 || mip + mips > texture.getMipLevels()) throw new IllegalArgumentException(mips + " mip levels starting from " + mip + " would be out of range for texture with only " + texture.getMipLevels() + " mip levels");
        return new View(card, work, targets, texture, real(texture), mip, mips);
    }

    @Override public GpuBuffer createBuffer(@Nullable Supplier<String> label, int usage, long size) {
        if (size <= 0) throw new IllegalArgumentException("Buffer size must be greater than zero");
        Buffer b = new Buffer(card, work, usage, size, false);
        gl.add(b);
        return b;
    }

    @Override public GpuBuffer createBuffer(@Nullable Supplier<String> label, int usage, ByteBuffer data) {
        if (!data.hasRemaining()) throw new IllegalArgumentException("Buffer source must not be empty");
        Buffer b = filled(usage, data);
        gl.add(b);
        return b;
    }

    Buffer filled(int usage, ByteBuffer data) {
        Buffer b = new Buffer(card, work, usage, data.remaining(), true);
        // nothing knows it yet, so this never gets in between what's drawn
        commands.write(b, 0, data);
        return b;
    }

    // ways to draw

    Pipe pipe(Pipe.How how) { return new Pipe(card, targets, kept, how, null); }

    Pipe pipe(RenderPipeline about) { return ready(about, null).join(); }

    /** One with shaders the game doesn't know, which are asked for again after all were thrown away. */
    Pipe pipe(RenderPipeline about, ShaderSource own) {
        CompletableFuture<Pipe> is = pipes.get(about);
        if (is == null) pipes.put(about, is = CompletableFuture.completedFuture(new Pipe(card, targets, kept, about, own, new HashMap<>())));
        return is.join();
    }

    /** It isn't used any more. */
    void drop(RenderPipeline about) {
        CompletableFuture<Pipe> is = pipes.remove(about);
        if (is == null) return;
        work.after(is.join()::close);
        commands.draws.forget();
    }

    Commands commands() { return commands; }

    Draws draws() { return commands.draws; }

    Numbers numbers() { return numbers; }

    private CompletableFuture<Pipe> ready(RenderPipeline about, @Nullable ShaderSource from) {
        CompletableFuture<Pipe> is = pipes.get(about);
        if (is == null) pipes.put(about, is = CompletableFuture.completedFuture(new Pipe(card, targets, kept, about, from == null ? shaders : from, read)));
        return is;
    }

    @Override public CompiledRenderPipeline precompilePipeline(RenderPipeline about, @Nullable ShaderSource from) {
        if (from != null && reading) {
            // it does that one after the other, so they're made on all threads together
            reading = false;
            for (RenderPipeline p : RenderPipelines.getStaticPipelines())
                if (!pipes.containsKey(p)) pipes.put(p, CompletableFuture.supplyAsync(() -> new Pipe(card, targets, kept, p, from, read), Util.backgroundExecutor()));
        }
        return ready(about, from).join();
    }

    @Override public void clearPipelineCache() {
        List<CompletableFuture<Pipe>> all = new ArrayList<>(pipes.values());
        pipes.clear();
        reading = true;
        for (var p : all) p.thenAccept(is -> work.after(is::close)).join();
        read.clear();
        commands.draws.forget();
    }

    // about it

    @Override public String getImplementationInformation() { return card.name + ", Vulkan " + card.version + ", driver " + card.driver; }

    @Override public List<String> getLastDebugMessages() { return List.of(); }

    @Override public boolean isDebuggingEnabled() { return false; }

    @Override public String getVendor() { return card.vendor; }

    @Override public String getBackendName() { return "Vulkan"; }

    @Override public String getVersion() { return card.version + " (driver " + card.driver + ")"; }

    @Override public String getRenderer() { return card.name; }

    @Override public int getMaxTextureSize() { return card.maxTexture; }

    @Override public int getUniformOffsetAlignment() { return card.uniformStep; }

    @Override public List<String> getEnabledExtensions() { return List.copyOf(card.extensions); }

    @Override public int getMaxSupportedAnisotropy() { return (int) card.anisotropy; }

    @Override public void close() {
        RenderSystem.assertOnRenderThread();
        kept.stop();
        commands.stop();
        work.idle();
        clearPipelineCache();
        numbers.close();
        if (nothing != null) nothing.close();
        if (blank != null) {
            blank.of.close();
            blank.close();
        }
        if (plain != null) plain.close();
        screen.close();
        work.close();
        targets.close();
        kept.close();
        // textures and buffers of other mods may still be there, and the system takes those back by itself
        now = null;
    }
}
