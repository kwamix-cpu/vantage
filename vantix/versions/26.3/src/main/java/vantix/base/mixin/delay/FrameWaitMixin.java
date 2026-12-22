package vantix.base.mixin.delay;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Latency;

/** Waits before the mouse and keyboard are looked at instead of after, for less input delay. */
@Mixin(Minecraft.class)
abstract class FrameWaitMixin {
    @Shadow @Final private FramerateLimitTracker framerateLimitTracker;

    @Inject(method = "run", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;pollEvents(Lcom/mojang/blaze3d/platform/SDLEventHandler;)V"))
    private void vantix$frame(CallbackInfo ci) {
        int fps = framerateLimitTracker.getFramerateLimit();
        Latency.frame(fps < 260 ? fps : 0);
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render()V"))
    private void vantix$draw(CallbackInfo ci) {
        Latency.drawing();
    }

    @WrapWithCondition(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/FramerateLimiter;limitDisplayFPS(I)V"))
    private boolean vantix$limit(int fps) {
        return !Latency.keepsLimit();
    }
}
