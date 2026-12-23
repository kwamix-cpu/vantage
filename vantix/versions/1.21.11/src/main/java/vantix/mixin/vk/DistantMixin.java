package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vulkan.Gpu;

/** Distant Horizons can draw with OpenGL itself or with what the game has. The second one is as fast here as the game. */
@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.wrappers.DependencySetup", remap = false)
public abstract class DistantMixin {
    @ModifyExpressionValue(method = "setRenderingApiBindingsFromConfigAsync", at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/core/config/types/ConfigEntry;get()Ljava/lang/Object;"), remap = false, require = 0)
    private Object vantix$games(Object way) { return Gpu.now() != null && way instanceof Enum<?> e ? Enum.valueOf(e.getDeclaringClass(), "BLAZE_3D") : way; }
}
