package vantix.draw;

import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.resources.Identifier;

import java.util.IdentityHashMap;
import java.util.Map;

/** Ways of drawing that go over everything, made to go behind what is there. */
public final class Behind {
    private Behind() {}

    private static final Map<RenderPipeline, RenderPipeline> MADE = new IdentityHashMap<>();

    public static RenderPipeline of(RenderPipeline usual) {
        return usual.getDepthStencilState() != null ? usual : MADE.computeIfAbsent(usual, Behind::make);
    }

    private static RenderPipeline make(RenderPipeline from) {
        Identifier name = from.getLocation();
        RenderPipeline.Builder to = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("vantix", "pipeline/behind/" + name.getNamespace() + "/" + name.getPath()))
                .withPrimitiveTopology(from.getPrimitiveTopology()).withPolygonMode(from.getPolygonMode()).withCull(from.isCull())
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false));
        from.getShaders().forEach((kind, shader) -> {
            if (kind == ShaderType.VERTEX) to.withVertexShader(shader);
            else to.withFragmentShader(shader);
        });
        for (int i = 0; i < from.getColorTargetStates().size(); i++) {
            if (from.getColorTargetStates().get(i) != null) to.withColorTargetState(i, from.getColorTargetStates().get(i));
        }
        for (int i = 0; i < from.getVertexFormatBindings().size(); i++) {
            if (from.getVertexFormatBindings().get(i) != null) to.withVertexBinding(i, from.getVertexFormatBindings().get(i));
        }
        from.getBindGroupLayouts().forEach(to::withBindGroupLayout);
        from.getShaderDefines().flags().forEach(to::withShaderDefine);
        return to.build();
    }
}
