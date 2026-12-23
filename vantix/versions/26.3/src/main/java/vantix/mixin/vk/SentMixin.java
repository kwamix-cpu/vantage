package vantix.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanQueue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.Show;

/** See {@link Show}. */
@Mixin(VulkanQueue.Submission.class)
public abstract class SentMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$settle(CallbackInfo ci) { Show.settle(); }
}
