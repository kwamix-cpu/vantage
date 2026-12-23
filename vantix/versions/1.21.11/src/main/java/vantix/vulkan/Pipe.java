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
    final RenderPipeline about;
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

    Pipe(Card card, Targets targets, KeptPipelines kept, RenderPipeline about, ShaderSource source, Map<Source, String> read) {
        this.card = card;
        this.targets = targets;
        this.kept = kept;
        this.about = about;
        fan = about.getVertexFormatMode() == VertexFormat.Mode.TRIANGLE_FAN && !card.fans;
        stride = about.getVertexFormat().getVertexSize();
        String first = text(source, read, about.getVertexShader(), ShaderType.VERTEX), second = text(source, read, about.getFragmentShader(), ShaderType.FRAGMENT);
        Spirv corner = shader(first, about.getVertexShader(), ShaderType.VERTEX, List.of()), color = shader(second, about.getFragmentShader(), ShaderType.FRAGMENT, List.of());
        if (corner != null && color != null) {
            // OpenGL doesn't mind a shader that reads something it's never given
            List<Shader.Missing> missing = new ArrayList<>();
            for (Spirv.Thing t : color.things) if (t.storage == Spirv.IN && corner.find(Spirv.OUT, t.name) == null) {
                Shader.Missing m = Shader.Missing.of(t.name, second);
                if (m != null) missing.add(m);
            }
            Spirv whole = missing.isEmpty() ? null : shader(first, about.getVertexShader(), ShaderType.VERTEX, missing);
            if (whole != null) corner = whole;
        }
        if (corner == null || color == null) {
            Vantix.LOG.error("Couldn't compile pipeline {}: {} shader was invalid", about.getLocation(), corner == null ? "vertex" : "fragment");
            valid = false;
            return;
        }
        connect(corner, color);
        shape(corner, color);
        corners = module(corner);
        colors = module(color);
        // most are only ever used for the game's own pictures
        get(VK10.VK_FORMAT_R8G8B8A8_UNORM, about.wantsDepthTexture() ? VK10.VK_FORMAT_D32_SFLOAT : 0);
        valid = true;
    }

    private @Nullable String text(ShaderSource from, Map<Source, String> read, Identifier id, ShaderType type) {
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

    private static @Nullable Spirv shader(@Nullable String text, Identifier id, ShaderType type, List<Shader.Missing> missing) { return text == null ? null : Shader.translate(text, type, id.toString(), missing); }

    /** What goes into the first shader comes from the corners, what it gives goes to the second one, all by name. */
    private void connect(Spirv corner, Spirv color) {
        VertexFormat format = about.getVertexFormat();
        List<String> names = format.getElementAttributeNames();
        int other = names.size();
        for (Spirv.Thing t : corner.things) if (t.storage == Spirv.IN) {
            int i = names.indexOf(t.name);
            VertexFormatElement e = i < 0 ? null : format.getElements().get(i);
            if (e != null && whole(e) == (t.numbers != 0)) {
                corner.location(t, i);
                inputs.add(new int[]{i, 0, kind(e), format.getOffset(e)});
            } else {
                // not there or something else, so it reads the same nothing for every corner
                corner.location(t, other);
                inputs.add(new int[]{other++, 1, new int[]{VK10.VK_FORMAT_R32G32B32A32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_SINT, VK10.VK_FORMAT_R32G32B32A32_UINT}[t.numbers], 0});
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
        for (RenderPipeline.UniformDescription u : about.getUniforms())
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
            boolean own = false, nothing = false;
            for (int i = 0; i < inputs.size(); i++) {
                int[] a = inputs.get(i);
                in.get(i).location(a[0]).binding(a[1]).format(a[2]).offset(a[3]);
                own |= a[1] == 0;
                nothing |= a[1] == 1;
            }
            VkVertexInputBindingDescription.Buffer from = VkVertexInputBindingDescription.calloc((own ? 1 : 0) + (nothing ? 1 : 0), stack);
            if (own) from.get(0).binding(0).stride(stride).inputRate(VK10.VK_VERTEX_INPUT_RATE_VERTEX);
            if (nothing) from.get(own ? 1 : 0).binding(1).stride(0).inputRate(VK10.VK_VERTEX_INPUT_RATE_VERTEX);

            VkPipelineRasterizationStateCreateInfo faces = VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default().lineWidth(1)
                    .polygonMode(about.getPolygonMode() == PolygonMode.WIREFRAME && card.wireframe ? VK10.VK_POLYGON_MODE_LINE : VK10.VK_POLYGON_MODE_FILL)
                    .cullMode(about.isCull() ? VK10.VK_CULL_MODE_BACK_BIT : VK10.VK_CULL_MODE_NONE)
                    // up is down here, just as in the pictures, so it's the other way around too
                    .frontFace(VK10.VK_FRONT_FACE_CLOCKWISE);
            if (about.getDepthBiasConstant() != 0 || about.getDepthBiasScaleFactor() != 0)
                faces.depthBiasEnable(true).depthBiasConstantFactor(about.getDepthBiasConstant()).depthBiasSlopeFactor(about.getDepthBiasScaleFactor());

            boolean tests = about.getDepthTestFunction() != DepthTestFunction.NO_DEPTH_TEST;
            VkPipelineDepthStencilStateCreateInfo far = VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default().depthTestEnable(tests)
                    .depthWriteEnable(tests && about.isWriteDepth()).depthCompareOp(switch (about.getDepthTestFunction()) {
                        case NO_DEPTH_TEST -> VK10.VK_COMPARE_OP_ALWAYS;
                        case EQUAL_DEPTH_TEST -> VK10.VK_COMPARE_OP_EQUAL;
                        case LEQUAL_DEPTH_TEST -> VK10.VK_COMPARE_OP_LESS_OR_EQUAL;
                        case LESS_DEPTH_TEST -> VK10.VK_COMPARE_OP_LESS;
                        case GREATER_DEPTH_TEST -> VK10.VK_COMPARE_OP_GREATER;
                    });

            VkPipelineColorBlendAttachmentState.Buffer mix = VkPipelineColorBlendAttachmentState.calloc(1, stack);
            mix.colorWriteMask((about.isWriteColor() ? VK10.VK_COLOR_COMPONENT_R_BIT | VK10.VK_COLOR_COMPONENT_G_BIT | VK10.VK_COLOR_COMPONENT_B_BIT : 0) | (about.isWriteAlpha() ? VK10.VK_COLOR_COMPONENT_A_BIT : 0));
            boolean logic = about.getColorLogic() != LogicOp.NONE && card.logic;
            if (about.getBlendFunction().isPresent()) {
                BlendFunction b = about.getBlendFunction().get();
                mix.blendEnable(true).colorBlendOp(VK10.VK_BLEND_OP_ADD).alphaBlendOp(VK10.VK_BLEND_OP_ADD)
                        .srcColorBlendFactor(factor(b.sourceColor().name())).dstColorBlendFactor(factor(b.destColor().name()))
                        .srcAlphaBlendFactor(factor(b.sourceAlpha().name())).dstAlphaBlendFactor(factor(b.destAlpha().name()));
            }
            VkPipelineColorBlendStateCreateInfo mixes = VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(mix).logicOpEnable(logic).logicOp(VK10.VK_LOGIC_OP_OR_REVERSE);

            IntBuffer later = stack.ints(VK10.VK_DYNAMIC_STATE_VIEWPORT, VK10.VK_DYNAMIC_STATE_SCISSOR);
            VkGraphicsPipelineCreateInfo.Buffer info = VkGraphicsPipelineCreateInfo.calloc(1, stack).sType$Default().pStages(shaders)
                    .pVertexInputState(VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default().pVertexAttributeDescriptions(in).pVertexBindingDescriptions(from))
                    .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(switch (about.getVertexFormatMode()) {
                        case LINES, TRIANGLES, QUADS -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
                        case DEBUG_LINES -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_LIST;
                        case DEBUG_LINE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_STRIP;
                        case POINTS -> VK10.VK_PRIMITIVE_TOPOLOGY_POINT_LIST;
                        case TRIANGLE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
                        case TRIANGLE_FAN -> fan ? VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST : VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_FAN;
                    }))
                    .pViewportState(VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1))
                    .pRasterizationState(faces).pDepthStencilState(far).pColorBlendState(mixes)
                    .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK10.VK_SAMPLE_COUNT_1_BIT))
                    .pDynamicState(VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default().pDynamicStates(later))
                    .layout(shape.pipes).renderPass(targets.way(color, depth)).basePipelineIndex(-1);
            LongBuffer out = stack.mallocLong(1);
            Answer.check(kept.make(store -> VK10.vkCreateGraphicsPipelines(card.device, store, info, null, out)), "The pipeline " + about.getLocation());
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
