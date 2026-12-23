package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.KeptPipelines;

import java.nio.LongBuffer;

/** See {@link KeptPipelines}. */
@Mixin(VulkanRenderPipeline.class)
public abstract class KeptPipelinesMixin {
    @WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCreateGraphicsPipelines(Lorg/lwjgl/vulkan/VkDevice;JLorg/lwjgl/vulkan/VkGraphicsPipelineCreateInfo$Buffer;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"))
    private static int vantix$kept(VkDevice device, long none, VkGraphicsPipelineCreateInfo.Buffer what, VkAllocationCallbacks memory, LongBuffer made, Operation<Integer> make, @Local(argsOnly = true) VulkanDevice own) {
        return ((KeptPipelines.Holder) own).vantix$pipelines().make(store -> make.call(device, store, what, memory, made));
    }
}
