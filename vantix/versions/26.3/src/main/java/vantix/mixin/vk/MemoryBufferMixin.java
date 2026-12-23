package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Memory;

import java.nio.LongBuffer;

/** See {@link Memory}. */
@Mixin(VulkanGpuBuffer.Direct.class)
public abstract class MemoryBufferMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/Vma;vmaCreateBuffer(JLorg/lwjgl/vulkan/VkBufferCreateInfo;Lorg/lwjgl/util/vma/VmaAllocationCreateInfo;Ljava/nio/LongBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/util/vma/VmaAllocationInfo;)I"))
    private static int vantix$make(long allocator, VkBufferCreateInfo what, VmaAllocationCreateInfo how, LongBuffer made, PointerBuffer memory, VmaAllocationInfo info, Operation<Integer> make) {
        return Memory.make(allocator, what.size(), how.flags(), flags -> make.call(allocator, what, how.flags(flags), made, memory, info));
    }
}
