package vantix.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanBackend;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import vantix.vk.Memory;

/** See {@link Memory}. */
@Mixin(VulkanBackend.class)
public abstract class MemoryBlockMixin {
    @ModifyArg(method = "createVma", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/Vma;vmaCreateAllocator(Lorg/lwjgl/util/vma/VmaAllocatorCreateInfo;Lorg/lwjgl/PointerBuffer;)I"))
    private static VmaAllocatorCreateInfo vantix$smaller(VmaAllocatorCreateInfo info) { return info.preferredLargeHeapBlockSize(Memory.BLOCK); }
}
