package vantix.base.mixin.delay;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSubmitInfo2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.input.Latency;

/** Tells NVIDIA's driver which frame each piece of work belongs to. */
@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.VulkanQueue$Submission")
abstract class VulkanSubmitMixin {
    @WrapOperation(method = "close", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSynchronization2;vkQueueSubmit2KHR(Lorg/lwjgl/vulkan/VkQueue;Lorg/lwjgl/vulkan/VkSubmitInfo2$Buffer;J)I", remap = false))
    private int vantix$submit(VkQueue queue, VkSubmitInfo2.Buffer work, long fence, Operation<Integer> submit) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Latency.submit(work, stack);
            return submit.call(queue, work, fence);
        }
    }
}
