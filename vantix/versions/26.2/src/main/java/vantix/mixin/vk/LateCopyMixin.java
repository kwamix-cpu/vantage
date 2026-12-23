package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vulkan.VulkanCommandEncoder;
import com.mojang.blaze3d.vulkan.VulkanTransientMemory;
import org.lwjgl.util.vma.Vma;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game begins each picture with a list of copies that is empty on most computers. It's only begun with the first copy here. */
@Mixin(VulkanTransientMemory.class)
public abstract class LateCopyMixin {
    @Shadow @Final private VulkanCommandEncoder encoder;
    @Shadow @Final private boolean useDeviceMemoryForMappedGpuStaging;
    @Shadow private VkCommandBuffer commandBuffer;

    @WrapOperation(method = "beginSubmit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanCommandEncoder;allocateAndBeginTransientCommandBuffer()Lorg/lwjgl/vulkan/VkCommandBuffer;"))
    private VkCommandBuffer vantix$notYet(VulkanCommandEncoder encoder, Operation<VkCommandBuffer> begin) { return null; }

    @WrapWithCondition(method = "beginSubmit", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanCommandEncoder;execute(Lorg/lwjgl/vulkan/VkCommandBuffer;)V"))
    private boolean vantix$nothing(VulkanCommandEncoder encoder, VkCommandBuffer commands) { return commands != null; }

    /** What is copied has to be there before anything else of the picture. */
    @Inject(method = "recordGpuMappedCopy", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkBufferCopy;calloc(ILorg/lwjgl/system/MemoryStack;)Lorg/lwjgl/vulkan/VkBufferCopy$Buffer;"))
    private void vantix$first(CallbackInfo ci) {
        if (commandBuffer != null) return;
        commandBuffer = encoder.allocateAndBeginTransientCommandBuffer();
        encoder.submissionBuilder.stages.get(0).commandBuffers().add(0, commandBuffer);
    }

    @WrapOperation(method = "endSubmit", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkEndCommandBuffer(Lorg/lwjgl/vulkan/VkCommandBuffer;)I"))
    private int vantix$end(VkCommandBuffer commands, Operation<Integer> end) { return commands == null ? VK10.VK_SUCCESS : end.call(commands); }

    /** On a processor with graphics in it everything can go to the graphics card's part, which 26.3 does as well. */
    @ModifyArg(method = "allocateVulkanBlock", at = @At(value = "INVOKE", target = "Lorg/lwjgl/util/vma/VmaAllocationCreateInfo;usage(I)Lorg/lwjgl/util/vma/VmaAllocationCreateInfo;"))
    private int vantix$place(int place) { return useDeviceMemoryForMappedGpuStaging ? Vma.VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE : place; }
}
