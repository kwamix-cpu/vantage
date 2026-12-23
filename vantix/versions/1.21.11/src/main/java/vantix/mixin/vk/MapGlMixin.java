package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vulkan.Gpu;

/** Xaero's maps leave out half of what they do without OpenGL. With our own Vulkan what they do with it works as well. */
@Pseudo
@Mixin(targets = {"xaero.common.graphics.OpenGlHelper", "xaero.map.graphics.OpenGlHelper"}, remap = false)
public abstract class MapGlMixin {
    @ModifyReturnValue(method = "isUsingOpenGL", at = @At("RETURN"), remap = false, require = 0)
    private static boolean vantix$works(boolean is) { return is || Gpu.now() != null; }
}
