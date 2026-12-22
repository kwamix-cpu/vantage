package vantage.mixin;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.PolygonMode;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Collection;
import java.util.Map;

/** Makes a copy of one of the game's pipelines with another vertex shader. */
@Mixin(RenderPipeline.class)
public interface RenderPipelineInvoker {
    @Invoker("<init>")
    static RenderPipeline vantage$create(Identifier location, Map<ShaderType, Identifier> shaders, ShaderDefines defines, Collection<BindGroupLayout> groups,
                                         ColorTargetState[] colors, DepthStencilState depth, PolygonMode polygons, boolean cull, VertexFormat[] formats,
                                         PrimitiveTopology topology, int constants, int sortKey) {
        throw new AssertionError();
    }
}
