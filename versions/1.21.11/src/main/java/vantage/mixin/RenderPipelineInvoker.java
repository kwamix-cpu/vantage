package vantage.mixin;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.LogicOp;
import com.mojang.blaze3d.platform.PolygonMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.Optional;

/** Makes a copy of one of the game's pipelines with another vertex shader. */
@Mixin(RenderPipeline.class)
public interface RenderPipelineInvoker {
    @Invoker("<init>")
    static RenderPipeline vantage$create(Identifier location, Identifier vertex, Identifier fragment, ShaderDefines defines, List<String> samplers,
                                         List<RenderPipeline.UniformDescription> uniforms, Optional<BlendFunction> blend, DepthTestFunction depth, PolygonMode polygons,
                                         boolean cull, boolean color, boolean alpha, boolean writeDepth, LogicOp logic, VertexFormat format, VertexFormat.Mode mode,
                                         float biasScale, float bias, int sortKey) {
        throw new AssertionError();
    }
}
