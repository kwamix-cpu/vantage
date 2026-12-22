package vantix.base.mixin.delay;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkDeviceCreateInfo;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.input.VulkanSetup;

/** Asks the graphics card for what it has against input delay. */
@Mixin(VulkanBackend.class)
abstract class VulkanDeviceMixin {
    @WrapOperation(method = "createDevice(Lcom/mojang/renderpearl/backend/vulkan/init/FeatureSet;Lcom/mojang/renderpearl/backend/vulkan/VulkanPhysicalDevice;)Lorg/lwjgl/vulkan/VkDevice;", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCreateDevice(Lorg/lwjgl/vulkan/VkPhysicalDevice;Lorg/lwjgl/vulkan/VkDeviceCreateInfo;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Lorg/lwjgl/PointerBuffer;)I", remap = false))
    private static int vantix$ask(VkPhysicalDevice card, VkDeviceCreateInfo info, VkAllocationCallbacks memory, PointerBuffer out, Operation<Integer> create) {
        VulkanSetup.device(card, info, MemoryStack.stackGet());
        int result = create.call(card, info, memory, out);
        return result != VK10.VK_SUCCESS && VulkanSetup.undo(info) ? create.call(card, info, memory, out) : result;
    }
}
