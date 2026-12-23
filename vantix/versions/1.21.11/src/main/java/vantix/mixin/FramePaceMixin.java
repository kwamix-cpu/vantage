package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import vantix.perf.FramePace;

/** See {@link FramePace}. */
@Mixin(RenderSystem.class)
public abstract class FramePaceMixin {
    @WrapMethod(method = "limitDisplayFPS")
    private static void vantix$pace(int fps, Operation<Void> late) {
        if (fps > 0) FramePace.wait(fps);
        else late.call(fps);
    }
}
