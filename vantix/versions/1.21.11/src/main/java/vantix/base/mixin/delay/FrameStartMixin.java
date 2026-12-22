package vantix.base.mixin.delay;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Latency;

/** Waits before the mouse and keyboard are looked at, for less input delay. */
@Mixin(RenderSystem.class)
abstract class FrameStartMixin {
    /** The second look comes after the frame went to the screen, so the wait belongs right before it. */
    @Inject(method = "flipFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;pollEvents()V", ordinal = 1))
    private static void vantix$frame(CallbackInfo ci) {
        int fps = Minecraft.getInstance().getFramerateLimitTracker().getFramerateLimit();
        Latency.frame(fps < 260 ? fps : 0);
    }
}
