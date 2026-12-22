package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.device.GpuSurface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

import java.util.Collection;

/** The same on Vulkan, where it has a name of its own. */
@Mixin(GpuSurface.PresentMode.class)
public abstract class AdaptiveModeMixin {
    @ModifyReturnValue(method = "getSupportedVsyncMode", at = @At("RETURN"))
    private static GpuSurface.PresentMode vantix$late(GpuSurface.PresentMode mode, @Local(argsOnly = true) Collection<GpuSurface.PresentMode> can, @Local(argsOnly = true) boolean vsync) {
        return vsync && Looks.Screen.ADAPTIVE.on() && can.contains(GpuSurface.PresentMode.FIFO_RELAXED) ? GpuSurface.PresentMode.FIFO_RELAXED : mode;
    }
}
