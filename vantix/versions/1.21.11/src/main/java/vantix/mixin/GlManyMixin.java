package vantix.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.opengl.GlBuffer;
import com.mojang.blaze3d.opengl.GlCommandEncoder;
import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.opengl.GlRenderPass;
import com.mojang.blaze3d.opengl.GlRenderPipeline;
import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.terrain.Many;

import java.nio.IntBuffer;
import java.util.List;

/** Many parts of the same buffers with one call. The game draws them one by one on this version. */
@Mixin(GlRenderPass.class)
public abstract class GlManyMixin implements Many {
    @Shadow @Final private GlCommandEncoder encoder;
    @Shadow protected @Nullable GlRenderPipeline pipeline;
    @Shadow @Final protected @Nullable GpuBuffer[] vertexBuffers;
    @Shadow protected @Nullable GpuBuffer indexBuffer;
    @Shadow protected VertexFormat.IndexType indexType;

    @Override
    public void vantix$many(PointerBuffer firsts, IntBuffer numbers, int count) {
        if (!encoder.trySetup((GlRenderPass) (Object) this, List.of())) return;
        encoder.getDevice().vertexArrayCache().bindVertexArray(pipeline.info().getVertexFormat(), (GlBuffer) vertexBuffers[0]);
        GlStateManager._glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ((GlBuffer) indexBuffer).handle);
        long at = MemoryUtil.memAddress(numbers);
        GL32C.nglMultiDrawElementsBaseVertex(GlConst.toGl(pipeline.info().getVertexFormatMode()), at, GlConst.toGl(indexType), MemoryUtil.memAddress(firsts), count, at + count * 4L);
    }
}
