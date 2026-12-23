package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanRenderPipeline;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Rendering;

import java.nio.LongBuffer;

/** See {@link Rendering}. */
@Mixin(VulkanRenderPipeline.class)
public abstract class OldPipelineMixin {
    @WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VK12;vkCreateGraphicsPipelines(Lorg/lwjgl/vulkan/VkDevice;JLorg/lwjgl/vulkan/VkGraphicsPipelineCreateInfo$Buffer;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"))
    private static int vantix$onto(VkDevice device, long store, VkGraphicsPipelineCreateInfo.Buffer what, VkAllocationCallbacks memory, LongBuffer made, Operation<Integer> make, @Local(argsOnly = true) VulkanDevice own) {
        long onto = what.pNext();
        Long pass = Rendering.pass(own, onto);
        if (pass == null) return make.call(device, store, what, memory, made);
        what.pNext(0L).renderPass(pass);
        try {
            return make.call(device, store, what, memory, made);
        } finally {
            what.pNext(onto);
        }
    }
}
