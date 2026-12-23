package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanGpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkBufferCopy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Starts;

import java.nio.ByteBuffer;

/** See {@link Starts}. */
@Mixin(VulkanDevice.class)
public abstract class StartBufferMixin {
    @WrapOperation(method = "createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanCommandEncoder;writeToBuffer(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Ljava/nio/ByteBuffer;)V"))
    private void vantix$fill(VulkanCommandEncoder encoder, GpuBufferSlice into, ByteBuffer what, Operation<Void> write) {
        int size = what.remaining();
        if (size == 0) return;
        GpuBufferSlice from = encoder.transientMemory().uploadStaging(what, 1L, 16);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VK12.vkCmdCopyBuffer(((Starts) encoder).vantix$starts(), ((VulkanGpuBuffer) from.buffer()).vkBuffer(), ((VulkanGpuBuffer) into.buffer()).vkBuffer(),
                    VkBufferCopy.calloc(1, stack).srcOffset(from.offset()).dstOffset(into.offset()).size(size));
        }
    }
}
