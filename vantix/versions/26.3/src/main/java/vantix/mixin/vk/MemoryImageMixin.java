package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import org.lwjgl.PointerBuffer;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Memory;

import java.nio.LongBuffer;

/** See {@link Memory}. */
@Mixin(VulkanGpuTexture.class)
public abstract class MemoryImageMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/Vma;vmaCreateImage(JLorg/lwjgl/vulkan/VkImageCreateInfo;Lorg/lwjgl/util/vma/VmaAllocationCreateInfo;Ljava/nio/LongBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/util/vma/VmaAllocationInfo;)I"))
    private int vantix$make(long allocator, VkImageCreateInfo what, VmaAllocationCreateInfo how, LongBuffer made, PointerBuffer memory, VmaAllocationInfo info, Operation<Integer> make, @Local(argsOnly = true) GpuFormat format) {
        return Memory.make(allocator, vantix$size(what, format), how.flags(), flags -> make.call(allocator, what, how.flags(flags), made, memory, info));
    }

    /** Without what the driver adds. All smaller copies together are a third of the big one. */
    @Unique
    private static long vantix$size(VkImageCreateInfo what, GpuFormat format) {
        long size = (long) format.blockSize() * what.extent().width() * what.extent().height() * what.arrayLayers();
        return what.mipLevels() > 1 ? size * 4 / 3 : size;
    }
}
