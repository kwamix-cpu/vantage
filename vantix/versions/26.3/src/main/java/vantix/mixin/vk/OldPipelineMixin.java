package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Bound;
import vantix.vk.Rendering;
import vantix.vk.SetKind;

import java.nio.LongBuffer;

/** See {@link Rendering}. */
@Mixin(VulkanRenderPipeline.class)
public abstract class OldPipelineMixin implements SetKind {
    @Shadow @Final private long descriptorSetLayout;

    @Override public long vantix$setKind() { return descriptorSetLayout; }

    /** A set that's made and not pushed is a plain one. */
    @WrapOperation(method = "compile", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkDescriptorSetLayoutCreateInfo;flags(I)Lorg/lwjgl/vulkan/VkDescriptorSetLayoutCreateInfo;"))
    private static VkDescriptorSetLayoutCreateInfo vantix$plain(VkDescriptorSetLayoutCreateInfo info, int flags, Operation<VkDescriptorSetLayoutCreateInfo> set) { return set.call(info, Bound.wantsAll() ? 0 : flags); }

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
