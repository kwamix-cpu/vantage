package vantix.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.look.Wide;

/** The wide-angle view goes on the world, and not on the hand or the screen. */
@Mixin(GameRenderer.class)
public abstract class WideMixin {
    @Shadow @Final private RenderTarget mainRenderTarget;
    @Shadow @Final private GameRenderState gameRenderState;
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void vantix$wide(CallbackInfo ci) {
        if (Wide.on()) Wide.draw(mainRenderTarget, resourcePool, 1 / Math.abs(gameRenderState.levelRenderState.cameraRenderState.projectionMatrix.m11()));
    }
}
