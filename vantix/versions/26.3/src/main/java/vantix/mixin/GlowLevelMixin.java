package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Glow;

/** See {@link Glow}. */
@Mixin(LevelRenderer.class)
public abstract class GlowLevelMixin {
    @Unique private boolean vantix$usual;

    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/PostChain;addToFrame(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;IILnet/minecraft/client/renderer/PostChain$TargetBundle;)V", ordinal = 0))
    private void vantix$lines(PostChain chain, FrameGraphBuilder frame, int width, int height, PostChain.TargetBundle targets, Operation<Void> add) {
        Glow.adding = vantix$usual = Glow.usual(chain);
        try {
            add.call(chain, frame, width, height, targets);
        } finally {
            Glow.adding = false;
        }
    }

    @WrapOperation(method = "blitEntityOutline", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitAndBlendToTexture(Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"))
    private void vantix$lay(RenderTarget lines, GpuTextureView to, GpuTextureView depth, Operation<Void> lay) {
        Glow.laying = vantix$usual;
        try {
            lay.call(lines, to, depth);
        } finally {
            Glow.laying = false;
        }
    }
}
