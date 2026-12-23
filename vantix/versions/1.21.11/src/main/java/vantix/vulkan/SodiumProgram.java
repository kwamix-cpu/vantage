package vantix.vulkan;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.gl.attribute.GlVertexAttributeBinding;
import net.caffeinemc.mods.sodium.client.gl.attribute.GlVertexAttributeFormat;
import net.caffeinemc.mods.sodium.client.gl.buffer.GlBuffer;
import net.caffeinemc.mods.sodium.client.gl.shader.GlProgram;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader;
import net.caffeinemc.mods.sodium.client.gl.shader.ShaderParser;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniform;
import net.caffeinemc.mods.sodium.client.gl.shader.uniform.GlUniformBlock;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderOptions;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ChunkShaderTextureSlot;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.DefaultShaderInterface;
import net.caffeinemc.mods.sodium.client.render.chunk.shader.ShaderBindingContext;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.IntFunction;

/**
 * Sodium's shaders for a part of the world, drawn with Vulkan. Sodium still says itself what to draw and sets its own
 * numbers, they only end up here and not in OpenGL. So whatever another mod changes about them works as well.
 */
public final class SodiumProgram extends GlProgram<ChunkShaderInterface> {
    private static final List<String> NAMES = List.of("a_Position", "a_Color", "a_TexCoord", "a_LightAndData");
    private static final List<String> EACH = List.of("u_RegionOffset", "u_CurrentTime");
    /** The one that's drawn with. */
    private static @Nullable SodiumProgram now;
    private static int count;

    private final Gpu gpu;
    private final Parts parts;
    private final RenderPipeline way;
    private final Map<Identifier, String> texts = new HashMap<>();
    private @Nullable Pass pass;

    /** What the numbers of a shader are called, and where they are. */
    private static final class Parts implements ShaderBindingContext {
        final Blocks blocks;
        final List<Blocks.One> ones;
        final String[] slots = new String[8];
        /** What the numbers are now. Those nobody sets are nothing, as with OpenGL. */
        final long whole, region;
        boolean newWhole = true, newRegion = true;

        Parts(Blocks blocks) {
            this.blocks = blocks;
            ones = new ArrayList<>(blocks.all.values());
            whole = MemoryUtil.nmemCalloc(1, Math.max(16, blocks.whole));
            region = MemoryUtil.nmemCalloc(1, Math.max(16, blocks.region));
        }

        void free() {
            MemoryUtil.nmemFree(whole);
            MemoryUtil.nmemFree(region);
        }

        @Override public <U extends GlUniform<?>> U bindUniform(String name, IntFunction<U> make) {
            U out = bindUniformOptional(name, make);
            if (out == null) throw new NullPointerException("No uniform exists with name: " + name);
            return out;
        }

        @Override public <U extends GlUniform<?>> @Nullable U bindUniformOptional(String name, IntFunction<U> make) {
            Blocks.One one = blocks.all.get(name);
            if (one != null) return make.apply(ones.indexOf(one));
            int picture = blocks.pictures.indexOf(name);
            return picture < 0 ? null : make.apply(ones.size() + picture);
        }

        @Override public GlUniformBlock bindUniformBlock(String name, int slot) {
            slots[slot] = name;
            return new GlUniformBlock(slot);
        }

        @Override public GlUniformBlock bindUniformBlockOptional(String name, int slot) { return bindUniformBlock(name, slot); }
    }

    public static SodiumProgram make(String path, ChunkShaderOptions options, GlVertexAttributeBinding[] corners) {
        String[] texts = new String[2];
        for (int i = 0; i < 2; i++)
            texts[i] = ShaderParser.parseShader(ShaderLoader.getShaderSource(Identifier.fromNamespaceAndPath("sodium", path + (i == 0 ? ".vsh" : ".fsh"))), options.constants()).src();
        return new SodiumProgram(new Parts(new Blocks(EACH, texts)), options, texts, corners);
    }

    private SodiumProgram(Parts parts, ChunkShaderOptions options, String[] shaders, GlVertexAttributeBinding[] corners) {
        super(0, nothing -> new DefaultShaderInterface(parts, options));
        this.parts = parts;
        gpu = Gpu.now();
        RenderPipeline game = options.pass().getPipeline();
        // each is another one, because the shaders may be different the next time
        Identifier[] ids = new Identifier[2];
        for (int i = 0; i < 2; i++) texts.put(ids[i] = Identifier.fromNamespaceAndPath("vantix", "sodium/" + count++), parts.blocks.fit(shaders[i]));
        RenderPipeline.Builder b = RenderPipeline.builder().withLocation(Identifier.fromNamespaceAndPath("sodium", game.getLocation().getPath())).withVertexShader(ids[0]).withFragmentShader(ids[1])
                .withVertexFormat(corners(corners), VertexFormat.Mode.TRIANGLES).withCull(game.isCull()).withColorWrite(game.isWriteColor(), game.isWriteAlpha())
                .withDepthTestFunction(game.getDepthTestFunction()).withDepthWrite(game.isWriteDepth()).withDepthBias(game.getDepthBiasScaleFactor(), game.getDepthBiasConstant())
                .withPolygonMode(game.getPolygonMode());
        if (game.getBlendFunction().isPresent()) b.withBlend(game.getBlendFunction().get());
        else b.withoutBlend();
        way = b.build();
        if (!pipe().valid) throw new IllegalStateException("Sodium's shaders for " + way.getLocation() + " don't work with Vulkan, the log says why");
    }

    private Pipe pipe() { return gpu.pipe(way, (id, kind) -> texts.get(id)); }

    /** How a corner of Sodium's is written down, for the names in its shaders. */
    private static VertexFormat corners(GlVertexAttributeBinding[] all) {
        GlVertexAttributeBinding[] in = all.clone();
        Arrays.sort(in, Comparator.comparingInt(GlVertexAttributeBinding::getPointer));
        VertexFormat.Builder out = VertexFormat.builder();
        int at = 0;
        for (int i = 0; i < in.length; i++) {
            GlVertexAttributeBinding a = in[i];
            if (a.getPointer() < at) throw new IllegalStateException("Sodium's corners overlap");
            if (a.getPointer() > at) out.padding(a.getPointer() - at);
            VertexFormatElement.Type type = type(a.getFormat());
            // small numbers that a shader doesn't get whole go from 0 to 1, like colors
            var usage = a.isIntType() || type == VertexFormatElement.Type.FLOAT ? VertexFormatElement.Usage.GENERIC : VertexFormatElement.Usage.COLOR;
            out.add(NAMES.get(a.getIndex()), element(type, usage, a.getCount()));
            at = a.getPointer() + a.getSize();
        }
        if (in.length > 0 && in[0].getStride() > at) out.padding(in[0].getStride() - at);
        return out.build();
    }

    private static final List<VertexFormatElement> OURS = new ArrayList<>();

    /** The game has a list of these for all, so the same one is taken again. */
    private static VertexFormatElement element(VertexFormatElement.Type type, VertexFormatElement.Usage usage, int count) {
        for (VertexFormatElement e : OURS) if (e.type() == type && e.usage() == usage && e.count() == count) return e;
        // mods that add some start at the front
        int id = VertexFormatElement.MAX_COUNT - 1;
        while (VertexFormatElement.byId(id) != null) id--;
        VertexFormatElement out = VertexFormatElement.register(id, 0, type, usage, count);
        OURS.add(out);
        return out;
    }

    private static VertexFormatElement.Type type(int gl) {
        if (gl == GlVertexAttributeFormat.FLOAT.typeId()) return VertexFormatElement.Type.FLOAT;
        return switch (gl) {
            case GL11C.GL_INT -> VertexFormatElement.Type.INT;
            case GL11C.GL_UNSIGNED_INT -> VertexFormatElement.Type.UINT;
            case GL11C.GL_SHORT -> VertexFormatElement.Type.SHORT;
            case GL11C.GL_UNSIGNED_SHORT -> VertexFormatElement.Type.USHORT;
            case GL11C.GL_BYTE -> VertexFormatElement.Type.BYTE;
            case GL11C.GL_UNSIGNED_BYTE -> VertexFormatElement.Type.UBYTE;
            default -> throw new IllegalArgumentException("Sodium has corners of a kind that's new: " + gl);
        };
    }

    // drawing

    /** Starts to draw to this. */
    public void start(RenderTarget to) {
        pipe();
        // Sodium has a setting for this
        gpu.work.ahead = Math.min(Work.AHEAD, SodiumClientMod.options().advanced.cpuRenderAheadLimit);
        pass = (Pass) gpu.createCommandEncoder().createRenderPass(() -> "Sodium", to.getColorTextureView(), OptionalInt.empty(), to.getDepthTextureView(), OptionalDouble.empty());
        pass.setPipeline(way);
        parts.newWhole = parts.newRegion = true;
        now = this;
    }

    @Override public void bind() {}

    @Override public void unbind() {
        now = null;
        if (pass != null) pass.close();
        pass = null;
    }

    @Override public void delete() {
        gpu.drop(way);
        parts.free();
        invalidateHandle();
    }

    /** Draws these. Three numbers for each, see {@link Draws#many}. */
    static void draw(GpuBuffer corners, GpuBuffer indices, VertexFormat.IndexType type, long numbers, int count) {
        SodiumProgram p = now;
        if (p == null || p.pass == null) throw new IllegalStateException("Sodium draws without a shader");
        Parts parts = p.parts;
        if (parts.newWhole) p.give(Blocks.WHOLE, parts.whole, parts.blocks.whole);
        if (parts.newRegion) p.give(Blocks.REGION, parts.region, parts.blocks.region);
        parts.newWhole = parts.newRegion = false;
        p.pass.setVertexBuffer(0, corners);
        p.pass.setIndexBuffer(indices, type);
        p.gpu.draws().many(numbers, count);
    }

    private void give(String name, long from, int size) {
        if (size > 0) pass.setUniform(name, gpu.numbers().put(from, size));
    }

    // what Sodium sets

    /** Where this number goes, or 0 when it isn't one the shader has. */
    private static long at(int index, int size) {
        SodiumProgram p = now;
        if (p == null || index < 0 || index >= p.parts.ones.size()) return 0;
        Blocks.One one = p.parts.ones.get(index);
        if (one.each) p.parts.newRegion = true;
        else p.parts.newWhole = true;
        return (one.each ? p.parts.region : p.parts.whole) + one.at;
    }

    public static void number(int index, int value) {
        long at = at(index, 4);
        if (at != 0) MemoryUtil.memPutInt(at, value);
    }

    public static void numbers(int index, float... values) {
        long at = at(index, values.length * 4);
        if (at != 0) for (int i = 0; i < values.length; i++) MemoryUtil.memPutFloat(at + i * 4L, values[i]);
    }

    public static void numbers(int index, java.nio.FloatBuffer values) {
        long at = at(index, values.remaining() * 4);
        if (at != 0) MemoryUtil.memCopy(MemoryUtil.memAddress(values), at, values.remaining() * 4L);
    }

    public static void block(int slot, GlBuffer data) {
        SodiumProgram p = now;
        if (p == null || p.pass == null) return;
        p.pass.setUniform(p.parts.slots[slot], SodiumList.of(data));
    }

    public static void picture(ChunkShaderTextureSlot slot, GpuTextureView picture, GpuSampler look) {
        SodiumProgram p = now;
        if (p != null && p.pass != null) p.pass.bindTexture(slot == ChunkShaderTextureSlot.BLOCK ? "u_BlockTex" : "u_LightTex", picture, look);
    }
}
