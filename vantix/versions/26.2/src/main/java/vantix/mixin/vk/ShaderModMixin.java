package vantix.mixin.vk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.vk.Bound;

/** Iris writes commands of its own, after which {@link Bound} knows nothing. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.vulkan.VulkanCommandBridge", remap = false)
public abstract class ShaderModMixin {
    @Inject(method = "commandBuffer", at = @At("HEAD"), require = 0)
    private static void vantix$forget(CallbackInfoReturnable<Object> cir) { Bound.forget(); }
}
