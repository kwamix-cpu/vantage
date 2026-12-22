package vantage.mixin;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.PolygonMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Makes a copy of one of the game's pipelines with another vertex shader. */
@Mixin(RenderPipeline.class)
public interface RenderPipelineInvoker {
    @Invoker("<init>")
    static RenderPipeline vantage$create(Identifier location, Identifier vertex, Identifier fragment, ShaderDefines defines, List<BindGroupLayout> groups,
                                         ColorTargetState[] colors, DepthStencilState depth, PolygonMode polygons, boolean cull, VertexFormat[] formats,
                                         PrimitiveTopology topology, int sortKey) {
        throw new AssertionError();
    }
}
