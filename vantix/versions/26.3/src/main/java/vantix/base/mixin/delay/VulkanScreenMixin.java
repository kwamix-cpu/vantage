package vantix.base.mixin.delay;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPresentInfoKHR;
import org.lwjgl.vulkan.VkQueue;
import org.lwjgl.vulkan.VkSwapchainCreateInfoKHR;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.input.Latency;
import vantix.input.VulkanSetup;

/** Follows each frame to the screen, for less input delay. */
@Mixin(VulkanGpuSurface.class)
abstract class VulkanScreenMixin {
    @WrapOperation(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSwapchain;vkCreateSwapchainKHR(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkSwapchainCreateInfoKHR;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I", remap = false))
    private int vantix$make(VkDevice device, VkSwapchainCreateInfoKHR info, VkAllocationCallbacks memory, LongBuffer out, Operation<Integer> create) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VulkanSetup.beforeSwapchain(info, stack);
            int result = create.call(device, info, memory, out);
            if (result == VK10.VK_SUCCESS) VulkanSetup.afterSwapchain(device, out.get(out.position()), info.presentMode(), stack);
            return result;
        }
    }

    @Inject(method = "destroySwapchain", at = @At("HEAD"))
    private void vantix$gone(CallbackInfo ci) {
        Latency.noSwapchain();
    }

    @WrapOperation(method = "present", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/KHRSwapchain;vkQueuePresentKHR(Lorg/lwjgl/vulkan/VkQueue;Lorg/lwjgl/vulkan/VkPresentInfoKHR;)I", remap = false))
    private int vantix$show(VkQueue queue, VkPresentInfoKHR info, Operation<Integer> present) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Latency.presenting(queue, info, stack);
            int result = present.call(queue, info);
            Latency.presented(stack);
            return result;
        }
    }
}
