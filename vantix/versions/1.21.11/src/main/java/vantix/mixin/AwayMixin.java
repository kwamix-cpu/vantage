package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In real full screen nothing of the game is seen while another window is in front, so it rests as if it were minimised. */
@Mixin(FramerateLimitTracker.class)
public abstract class AwayMixin {
    @WrapOperation(method = "getThrottleReason", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;isIconified()Z"))
    private boolean vantix$hidden(Window window, Operation<Boolean> minimised) {
        return minimised.call(window) || window.isFullscreen() && !Minecraft.getInstance().isWindowActive();
    }
}
