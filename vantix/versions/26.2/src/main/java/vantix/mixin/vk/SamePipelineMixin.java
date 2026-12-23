package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderPassBackend;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Passes;

/** The game sets the same pipeline for one draw after the other. Shader mods change it underneath, so not with those. */
@Mixin(RenderPass.class)
public abstract class SamePipelineMixin {
    @Shadow private boolean isClosed;

    @Unique private RenderPipeline vantix$last;

    @WrapMethod(method = "setPipeline")
    private void vantix$once(RenderPipeline pipeline, Operation<Void> set) {
        if (!Passes.SHADERS && pipeline != null && pipeline == vantix$last) return;
        vantix$last = null;
        set.call(pipeline);
        vantix$last = pipeline;
    }

    /** What's set on a pass that's over would end up in the next one. */
    @WrapWithCondition(method = "bindTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPassBackend;bindTexture(Ljava/lang/String;Lcom/mojang/blaze3d/textures/GpuTextureView;Lcom/mojang/blaze3d/textures/GpuSampler;)V"))
    private boolean vantix$open(RenderPassBackend to, String name, GpuTextureView view, GpuSampler sampler) { return !isClosed; }

    @WrapWithCondition(method = "setUniform(Ljava/lang/String;Lcom/mojang/blaze3d/buffers/GpuBuffer;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPassBackend;setUniform(Ljava/lang/String;Lcom/mojang/blaze3d/buffers/GpuBuffer;)V"))
    private boolean vantix$open(RenderPassBackend to, String name, GpuBuffer value) { return !isClosed; }

    @WrapWithCondition(method = "setUniform(Ljava/lang/String;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPassBackend;setUniform(Ljava/lang/String;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"))
    private boolean vantix$open(RenderPassBackend to, String name, GpuBufferSlice value) { return !isClosed; }
}
