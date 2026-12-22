package vantix.base.mixin.delay;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Latency;

/** Waits before the mouse and keyboard are looked at instead of after, for less input delay. */
@Mixin(Minecraft.class)
abstract class FrameWaitMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
    private void vantix$draw(CallbackInfo ci) {
        Latency.drawing();
    }

    @WrapWithCondition(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;limitDisplayFPS(I)V"))
    private boolean vantix$limit(int fps) {
        return !Latency.keepsLimit();
    }
}
