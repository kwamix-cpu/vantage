package vantix.draw;

import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;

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
        to.withVertexShader(from.getVertexShader()).withFragmentShader(from.getFragmentShader());
        for (int i = 0; i < from.getColorTargetStates().length; i++) {
            if (from.getColorTargetStates()[i] != null) to.withColorTargetState(i, from.getColorTargetStates()[i]);
        }
        for (int i = 0; i < from.getVertexFormatBindings().length; i++) {
            if (from.getVertexFormatBindings()[i] != null) to.withVertexBinding(i, from.getVertexFormatBindings()[i]);
        }
        from.getBindGroupLayouts().forEach(to::withBindGroupLayout);
        from.getShaderDefines().flags().forEach(to::withShaderDefine);
        return to.build();
    }
}
