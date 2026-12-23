package vantix.vulkan;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.CompiledRenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.LogicOp;
import com.mojang.blaze3d.platform.PolygonMode;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.ShaderSource;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkDescriptorSetLayoutBinding;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineLayoutCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;
import org.lwjgl.vulkan.VkVertexInputAttributeDescription;
import org.lwjgl.vulkan.VkVertexInputBindingDescription;
import vantix.Vantix;
import vantix.vk.KeptPipelines;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A way to draw, ready for the graphics card. There's one for each kind of picture it's used to draw to. */
final class Pipe implements CompiledRenderPipeline {
    /** What its shaders read, in order. */
    static final class Shape {
        int size;
        /** The numbers of their names, see {@link Names}, what they are, and for numbers read like a texture which kind. */
        int[] names, kinds, texels;
        long layout, pipes;
    }

    private final Card card;
    private final Targets targets;
    private final KeptPipelines kept;
    final How how;
    /** What the game calls it, or null when a mod made it with OpenGL. */
    final @Nullable RenderPipeline about;
    private final Map<Long, Long> made = new LinkedHashMap<>();
    private long corners, colors;
    final Shape shape = new Shape();
    private final List<int[]> inputs = new ArrayList<>();
    final boolean valid;
    /** Fans drawn as triangles, for cards without them. */
    final boolean fan;
    final int stride;

    /** A shader's file and what's switched on in it. The game counts on one that was read once to stay, also where it can't be read again. */
    record Source(Identifier id, ShaderType type, ShaderDefines on) {}

    /** Where the shaders get what they know about a corner from. */
    interface Corners {
        /** Which buffer it's in, what kind it is and where it starts, or null when it's not there. What's asked for has these numbers, see {@link Spirv.Thing}. */
        int @Nullable [] find(String name, int numbers);

        /** Told first what will be asked for. */
        default void wanted(List<String> names) {}

        /** The buffers: which one, how far it is to the next corner, and whether it's the same for a whole copy. */
        int[][] buffers();
    }

    /**
     * All that's to know for one, in Vulkan's own numbers. How colors are mixed is null when they aren't: where new
     * and old ones are multiplied with and what's done with them, for colors and then for how see-through it is.
     */
    record How(String name, @Nullable String first, @Nullable String second, Corners corners, int topology, boolean lines, int cull, int front, float push, float pushMore,
               boolean tests, boolean writes, int compare, int colors, int @Nullable [] mix, boolean logic, int depth) {}

    Pipe(Card card, Targets targets, KeptPipelines kept, RenderPipeline about, ShaderSource source, Map<Source, String> read) {
        this(card, targets, kept, how(card, about, text(about, source, read, about.getVertexShader(), ShaderType.VERTEX), text(about, source, read, about.getFragmentShader(), ShaderType.FRAGMENT)), about);
    }

    Pipe(Card card, Targets targets, KeptPipelines kept, How how, @Nullable RenderPipeline about) {
        this.card = card;
        this.targets = targets;
        this.kept = kept;
        this.how = how;
        this.about = about;
        fan = how.topology == VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_FAN && !card.fans;
        stride = about == null ? 0 : about.getVertexFormat().getVertexSize();
        String first = how.first, second = how.second;
        Spirv corner = shader(first, ShaderType.VERTEX, List.of()), color = shader(second, ShaderType.FRAGMENT, List.of());
        if (corner != null && color != null) {
            // OpenGL doesn't mind a shader that reads something it's never given
            List<Shader.Missing> missing = new ArrayList<>();
            for (Spirv.Thing t : color.things) if (t.storage == Spirv.IN && corner.find(Spirv.OUT, t.name) == null) {
                Shader.Missing m = Shader.Missing.of(t.name, second);
                if (m != null) missing.add(m);
            }
            Spirv whole = missing.isEmpty() ? null : shader(first, ShaderType.VERTEX, missing);
            if (whole != null) corner = whole;
        }
        if (corner == null || color == null) {
            Vantix.LOG.error("Couldn't compile pipeline {}: {} shader was invalid", how.name, corner == null ? "vertex" : "fragment");
            valid = false;
            return;
        }
        connect(corner, color);
        shape(corner, color);
        corners = module(corner);
        colors = module(color);
        // most are only ever used for the game's own pictures
        if (about != null) get(VK10.VK_FORMAT_R8G8B8A8_UNORM, how.depth);
        valid = true;
    }

    private static @Nullable String text(RenderPipeline about, ShaderSource from, Map<Source, String> read, Identifier id, ShaderType type) {
        Source key = new Source(id, type, about.getShaderDefines());
        String text = read.get(key);
        if (text != null) return text;
        String source = from.get(id, type);
        if (source == null) {
            Vantix.LOG.error("Couldn't find source for {} shader ({})", type, id);
            return null;
        }
        read.put(key, text = GlslPreprocessor.injectDefines(source, about.getShaderDefines()));
        return text;
    }

    private @Nullable Spirv shader(@Nullable String text, ShaderType type, List<Shader.Missing> missing) { return text == null ? null : Shader.translate(text, type, how.name, missing); }

    /** The same as the game says it. */
    private static How how(Card card, RenderPipeline about, @Nullable String first, @Nullable String second) {
        VertexFormat format = about.getVertexFormat();
        List<String> names = new ArrayList<>(format.getElementAttributeNames());
        Corners corners = new Corners() {
            /** What has no such name gets the first place that nobody else has, as with OpenGL. Flashback asks for "UV" where it's "UV0". */
            @Override public void wanted(List<String> all) {
                int free = 0;
                for (String name : all) if (!names.contains(name)) {
                    while (free < names.size() && all.contains(names.get(free))) free++;
                    if (free == names.size()) return;
                    names.set(free, name);
                }
            }

            @Override public int @Nullable [] find(String name, int numbers) {
                int i = names.indexOf(name);
                VertexFormatElement e = i < 0 ? null : format.getElements().get(i);
                return e == null || whole(e) != (numbers != 0) ? null : new int[]{0, signed(kind(e), numbers), format.getOffset(e)};
            }

            @Override public int[][] buffers() { return new int[][]{{0, format.getVertexSize(), 0}}; }
        };
        BlendFunction b = about.getBlendFunction().orElse(null);
        int[] mix = b == null ? null : new int[]{factor(b.sourceColor().name()), factor(b.destColor().name()), VK10.VK_BLEND_OP_ADD, factor(b.sourceAlpha().name()), factor(b.destAlpha().name()), VK10.VK_BLEND_OP_ADD};
        boolean tests = about.getDepthTestFunction() != DepthTestFunction.NO_DEPTH_TEST;
        return new How(about.getLocation().toString(), first, second, corners, switch (about.getVertexFormatMode()) {
            case LINES, TRIANGLES, QUADS -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
            case DEBUG_LINES -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_LIST;
            case DEBUG_LINE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_STRIP;
            case POINTS -> VK10.VK_PRIMITIVE_TOPOLOGY_POINT_LIST;
            case TRIANGLE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
            case TRIANGLE_FAN -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_FAN;
            // up is down here, just as in the pictures, so it's the other way around too
        }, about.getPolygonMode() == PolygonMode.WIREFRAME, about.isCull() ? VK10.VK_CULL_MODE_BACK_BIT : VK10.VK_CULL_MODE_NONE, VK10.VK_FRONT_FACE_CLOCKWISE,
                about.getDepthBiasConstant(), about.getDepthBiasScaleFactor(), tests, tests && about.isWriteDepth(), switch (about.getDepthTestFunction()) {
            case NO_DEPTH_TEST -> VK10.VK_COMPARE_OP_ALWAYS;
            case EQUAL_DEPTH_TEST -> VK10.VK_COMPARE_OP_EQUAL;
            case LEQUAL_DEPTH_TEST -> VK10.VK_COMPARE_OP_LESS_OR_EQUAL;
            case LESS_DEPTH_TEST -> VK10.VK_COMPARE_OP_LESS;
            case GREATER_DEPTH_TEST -> VK10.VK_COMPARE_OP_GREATER;
        }, (about.isWriteColor() ? VK10.VK_COLOR_COMPONENT_R_BIT | VK10.VK_COLOR_COMPONENT_G_BIT | VK10.VK_COLOR_COMPONENT_B_BIT : 0) | (about.isWriteAlpha() ? VK10.VK_COLOR_COMPONENT_A_BIT : 0),
                mix, about.getColorLogic() != LogicOp.NONE, about.wantsDepthTexture() ? VK10.VK_FORMAT_D32_SFLOAT : 0);
    }

    /** What goes into the first shader comes from the corners, what it gives goes to the second one, all by name. */
    private void connect(Spirv corner, Spirv color) {
        int at = 0;
        List<String> wanted = new ArrayList<>();
        for (Spirv.Thing t : corner.things) if (t.storage == Spirv.IN) wanted.add(t.name);
        how.corners.wanted(wanted);
        for (Spirv.Thing t : corner.things) if (t.storage == Spirv.IN) {
            int[] is = how.corners.find(t.name, t.numbers);
            corner.location(t, at);
            if (is != null) inputs.add(new int[]{at++, is[0], is[1], is[2]});
            else {
                // not there or something else, so it reads the same nothing for every corner
                inputs.add(new int[]{at++, 1, new int[]{VK10.VK_FORMAT_R32G32B32A32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_SINT, VK10.VK_FORMAT_R32G32B32A32_UINT}[t.numbers], 0});
            }
        }
        int free = 0;
        for (Spirv.Thing t : corner.things) if (t.storage == Spirv.OUT) free = Math.max(free, corner.location(t) + 4);
        for (Spirv.Thing t : color.things) if (t.storage == Spirv.IN) {
            Spirv.Thing from = corner.find(Spirv.OUT, t.name);
            if (from != null) color.location(t, corner.location(from));
            else color.location(t, free++);
        }
    }

    /** Whole numbers below 0 or not, whichever the shader asks for. OpenGL doesn't mind when the corners say something else. */
    static int signed(int kind, int numbers) {
        boolean below = switch (kind) {
            case VK10.VK_FORMAT_R8_SINT, VK10.VK_FORMAT_R8G8_SINT, VK10.VK_FORMAT_R8G8B8A8_SINT, VK10.VK_FORMAT_R16_SINT, VK10.VK_FORMAT_R16G16_SINT, VK10.VK_FORMAT_R16G16B16A16_SINT,
                 VK10.VK_FORMAT_R32_SINT, VK10.VK_FORMAT_R32G32_SINT, VK10.VK_FORMAT_R32G32B32_SINT, VK10.VK_FORMAT_R32G32B32A32_SINT -> true;
            default -> false;
        };
        return numbers == 1 && !below ? kind + 1 : numbers == 2 && below ? kind - 1 : kind;
    }

    /** Whether shaders get these as whole numbers. */
    private static boolean whole(VertexFormatElement e) {
        return e.type() != VertexFormatElement.Type.FLOAT && e.usage() != VertexFormatElement.Usage.COLOR && e.usage() != VertexFormatElement.Usage.NORMAL;
    }

    private static int kind(VertexFormatElement e) {
        boolean parts = e.usage() == VertexFormatElement.Usage.COLOR || e.usage() == VertexFormatElement.Usage.NORMAL;
        // few cards read three small numbers at once, and there's always a fourth byte
        int n = e.count() == 3 && e.type() != VertexFormatElement.Type.FLOAT ? 3 : e.count() - 1;
        return (switch (e.type()) {
            case FLOAT -> new int[]{VK10.VK_FORMAT_R32_SFLOAT, VK10.VK_FORMAT_R32G32_SFLOAT, VK10.VK_FORMAT_R32G32B32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_SFLOAT};
            case UBYTE -> parts ? new int[]{VK10.VK_FORMAT_R8_UNORM, VK10.VK_FORMAT_R8G8_UNORM, 0, VK10.VK_FORMAT_R8G8B8A8_UNORM}
                    : new int[]{VK10.VK_FORMAT_R8_UINT, VK10.VK_FORMAT_R8G8_UINT, 0, VK10.VK_FORMAT_R8G8B8A8_UINT};
            case BYTE -> parts ? new int[]{VK10.VK_FORMAT_R8_SNORM, VK10.VK_FORMAT_R8G8_SNORM, 0, VK10.VK_FORMAT_R8G8B8A8_SNORM}
                    : new int[]{VK10.VK_FORMAT_R8_SINT, VK10.VK_FORMAT_R8G8_SINT, 0, VK10.VK_FORMAT_R8G8B8A8_SINT};
            case USHORT -> parts ? new int[]{VK10.VK_FORMAT_R16_UNORM, VK10.VK_FORMAT_R16G16_UNORM, 0, VK10.VK_FORMAT_R16G16B16A16_UNORM}
                    : new int[]{VK10.VK_FORMAT_R16_UINT, VK10.VK_FORMAT_R16G16_UINT, 0, VK10.VK_FORMAT_R16G16B16A16_UINT};
            case SHORT -> parts ? new int[]{VK10.VK_FORMAT_R16_SNORM, VK10.VK_FORMAT_R16G16_SNORM, 0, VK10.VK_FORMAT_R16G16B16A16_SNORM}
                    : new int[]{VK10.VK_FORMAT_R16_SINT, VK10.VK_FORMAT_R16G16_SINT, 0, VK10.VK_FORMAT_R16G16B16A16_SINT};
            case UINT -> new int[]{VK10.VK_FORMAT_R32_UINT, VK10.VK_FORMAT_R32G32_UINT, VK10.VK_FORMAT_R32G32B32_UINT, VK10.VK_FORMAT_R32G32B32A32_UINT};
            case INT -> new int[]{VK10.VK_FORMAT_R32_SINT, VK10.VK_FORMAT_R32G32_SINT, VK10.VK_FORMAT_R32G32B32_SINT, VK10.VK_FORMAT_R32G32B32A32_SINT};
        })[n];
    }

    private void shape(Spirv corner, Spirv color) {
        Map<String, Integer> all = new LinkedHashMap<>();
        List<Spirv.Thing> things = new ArrayList<>();
        for (Spirv s : new Spirv[]{corner, color}) for (Spirv.Thing t : s.things) {
            if (t.storage != Spirv.UNIFORM && t.storage != Spirv.UNIFORM_CONSTANT) continue;
            Integer at = all.putIfAbsent(t.name, things.size());
            if (at == null) things.add(t);
            s.binding(t, at == null ? things.size() - 1 : at);
        }
        int n = things.size(), moving = 0;
        shape.size = n;
        shape.names = new int[n];
        shape.kinds = new int[n];
        shape.texels = new int[n];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkDescriptorSetLayoutBinding.Buffer slots = VkDescriptorSetLayoutBinding.calloc(n, stack);
            for (int i = 0; i < n; i++) {
                Spirv.Thing t = things.get(i);
                shape.names[i] = Names.of(t.name);
                shape.kinds[i] = t.storage == Spirv.UNIFORM ? moving++ < card.movingUniforms ? VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER_DYNAMIC : VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER
                        : t.texels ? VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER : VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
                if (t.texels) shape.texels[i] = texels(t);
                slots.get(i).binding(i).descriptorType(shape.kinds[i]).descriptorCount(1).stageFlags(VK10.VK_SHADER_STAGE_VERTEX_BIT | VK10.VK_SHADER_STAGE_FRAGMENT_BIT);
            }
            LongBuffer out = stack.mallocLong(1);
            Answer.check(VK10.vkCreateDescriptorSetLayout(card.device, VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default().pBindings(slots), null, out), "What shaders read");
            shape.layout = out.get(0);
            Answer.check(VK10.vkCreatePipelineLayout(card.device, VkPipelineLayoutCreateInfo.calloc(stack).sType$Default().setLayoutCount(1).pSetLayouts(stack.longs(shape.layout)), null, out), "What shaders read");
            shape.pipes = out.get(0);
        }
    }

    private int texels(Spirv.Thing t) {
        if (about != null) for (RenderPipeline.UniformDescription u : about.getUniforms())
            if (u.type() == UniformType.TEXEL_BUFFER && u.name().equals(t.name) && u.textureFormat() != null) return Texture.kind(u.textureFormat());
        return t.numbers != 0 ? VK10.VK_FORMAT_R8_SINT : VK10.VK_FORMAT_R8G8B8A8_UNORM;
    }

    private long module(Spirv s) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer code = org.lwjgl.system.MemoryUtil.memAlloc(s.code.length * 4);
            code.asIntBuffer().put(s.code);
            LongBuffer out = stack.mallocLong(1);
            try {
                Answer.check(VK10.vkCreateShaderModule(card.device, VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(code), null, out), "A shader");
            } finally {
                org.lwjgl.system.MemoryUtil.memFree(code);
            }
            return out.get(0);
        }
    }

    private long lastKey = -1, last;

    /** The one for drawing to these kinds of pictures. */
    long get(int color, int depth) {
        long key = (long) color << 32 | depth;
        if (key == lastKey) return last;
        Long is = made.get(key);
        if (is == null) made.put(key, is = make(color, depth));
        lastKey = key;
        return last = is;
    }

    private long make(int color, int depth) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer start = stack.UTF8("main");
            VkPipelineShaderStageCreateInfo.Buffer shaders = VkPipelineShaderStageCreateInfo.calloc(2, stack);
            shaders.get(0).sType$Default().stage(VK10.VK_SHADER_STAGE_VERTEX_BIT).module(corners).pName(start);
            shaders.get(1).sType$Default().stage(VK10.VK_SHADER_STAGE_FRAGMENT_BIT).module(colors).pName(start);

            VkVertexInputAttributeDescription.Buffer in = VkVertexInputAttributeDescription.calloc(inputs.size(), stack);
            List<int[]> buffers = new ArrayList<>();
            for (int[] b : how.corners.buffers()) if (inputs.stream().anyMatch(i -> i[1] == b[0])) buffers.add(b);
            if (inputs.stream().anyMatch(i -> i[1] == 1)) buffers.add(new int[]{1, 0, 0});
            for (int i = 0; i < inputs.size(); i++) {
                int[] a = inputs.get(i);
                in.get(i).location(a[0]).binding(a[1]).format(a[2]).offset(a[3]);
            }
            VkVertexInputBindingDescription.Buffer from = VkVertexInputBindingDescription.calloc(buffers.size(), stack);
            for (int i = 0; i < buffers.size(); i++) {
                int[] b = buffers.get(i);
                from.get(i).binding(b[0]).stride(b[1]).inputRate(b[2] == 0 ? VK10.VK_VERTEX_INPUT_RATE_VERTEX : VK10.VK_VERTEX_INPUT_RATE_INSTANCE);
            }

            VkPipelineRasterizationStateCreateInfo faces = VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default().lineWidth(1)
                    .polygonMode(how.lines && card.wireframe ? VK10.VK_POLYGON_MODE_LINE : VK10.VK_POLYGON_MODE_FILL).cullMode(how.cull).frontFace(how.front);
            if (how.push != 0 || how.pushMore != 0) faces.depthBiasEnable(true).depthBiasConstantFactor(how.push).depthBiasSlopeFactor(how.pushMore);

            VkPipelineDepthStencilStateCreateInfo far = VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default().depthTestEnable(how.tests)
                    .depthWriteEnable(how.writes).depthCompareOp(how.compare);

            VkPipelineColorBlendAttachmentState.Buffer mix = VkPipelineColorBlendAttachmentState.calloc(1, stack).colorWriteMask(how.colors);
            boolean logic = how.logic && card.logic;
            int[] m = how.mix;
            if (m != null) mix.blendEnable(true).srcColorBlendFactor(m[0]).dstColorBlendFactor(m[1]).colorBlendOp(m[2]).srcAlphaBlendFactor(m[3]).dstAlphaBlendFactor(m[4]).alphaBlendOp(m[5]);
            VkPipelineColorBlendStateCreateInfo mixes = VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(mix).logicOpEnable(logic).logicOp(VK10.VK_LOGIC_OP_OR_REVERSE);

            IntBuffer later = stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR);
            VkGraphicsPipelineCreateInfo.Buffer info = VkGraphicsPipelineCreateInfo.calloc(1, stack).sType$Default().pStages(shaders)
                    .pVertexInputState(VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default().pVertexAttributeDescriptions(in).pVertexBindingDescriptions(from))
                    .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(fan ? VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST : how.topology))
                    .pViewportState(VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1))
                    .pRasterizationState(faces).pDepthStencilState(far).pColorBlendState(mixes)
                    .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT))
                    .pDynamicState(VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default().pDynamicStates(later))
                    .layout(shape.pipes).renderPass(targets.way(color, depth)).basePipelineIndex(-1);
            LongBuffer out = stack.mallocLong(1);
            Answer.check(kept.make(store -> VK10.vkCreateGraphicsPipelines(card.device, store, info, null, out)), "The pipeline " + how.name);
            return out.get(0);
        }
    }

    private static int factor(String name) {
        return switch (name) {
            case "ZERO" -> VK10.VK_BLEND_FACTOR_ZERO;
            case "ONE" -> VK10.VK_BLEND_FACTOR_ONE;
            case "SRC_COLOR" -> VK10.VK_BLEND_FACTOR_SRC_COLOR;
            case "ONE_MINUS_SRC_COLOR" -> VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_COLOR;
            case "DST_COLOR" -> VK10.VK_BLEND_FACTOR_DST_COLOR;
            case "ONE_MINUS_DST_COLOR" -> VK10.VK_BLEND_FACTOR_ONE_MINUS_DST_COLOR;
            case "SRC_ALPHA" -> VK10.VK_BLEND_FACTOR_SRC_ALPHA;
            case "ONE_MINUS_SRC_ALPHA" -> VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
            case "DST_ALPHA" -> VK10.VK_BLEND_FACTOR_DST_ALPHA;
            case "ONE_MINUS_DST_ALPHA" -> VK10.VK_BLEND_FACTOR_ONE_MINUS_DST_ALPHA;
            case "SRC_ALPHA_SATURATE" -> VK10.VK_BLEND_FACTOR_SRC_ALPHA_SATURATE;
            case "CONSTANT_COLOR" -> VK10.VK_BLEND_FACTOR_CONSTANT_COLOR;
            case "ONE_MINUS_CONSTANT_COLOR" -> VK10.VK_BLEND_FACTOR_ONE_MINUS_CONSTANT_COLOR;
            case "CONSTANT_ALPHA" -> VK10.VK_BLEND_FACTOR_CONSTANT_ALPHA;
            case "ONE_MINUS_CONSTANT_ALPHA" -> VK10.VK_BLEND_FACTOR_ONE_MINUS_CONSTANT_ALPHA;
            default -> throw new IllegalArgumentException(name);
        };
    }

    @Override public boolean isValid() { return valid; }

    void close() {
        for (long p : made.values()) VK10.vkDestroyPipeline(card.device, p, null);
        VK10.vkDestroyPipelineLayout(card.device, shape.pipes, null);
        VK10.vkDestroyDescriptorSetLayout(card.device, shape.layout, null);
        VK10.vkDestroyShaderModule(card.device, corners, null);
        VK10.vkDestroyShaderModule(card.device, colors, null);
        made.clear();
    }
}
