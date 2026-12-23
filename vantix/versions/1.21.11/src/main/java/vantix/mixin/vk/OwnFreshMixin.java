package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.GraphicsWorkarounds;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vulkan.Gpu;

/** Writing over what the last draw reads means that the card has to stop drawing in between. New memory costs next to nothing. */
@Mixin(GraphicsWorkarounds.class)
public abstract class OwnFreshMixin {
    @ModifyReturnValue(method = "alwaysCreateFreshImmediateBuffer", at = @At("RETURN"))
    private boolean vantix$fresh(boolean is) { return is || Gpu.now() != null; }
}
