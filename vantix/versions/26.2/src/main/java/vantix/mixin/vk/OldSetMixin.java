package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vulkan.VulkanBindGroupLayout;
import org.lwjgl.vulkan.VkDescriptorSetLayoutCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.vk.Bound;

@Mixin(VulkanBindGroupLayout.class)
public abstract class OldSetMixin {
    /** A set that's made and not pushed is a plain one. */
    @WrapOperation(method = "create", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkDescriptorSetLayoutCreateInfo;flags(I)Lorg/lwjgl/vulkan/VkDescriptorSetLayoutCreateInfo;"))
    private static VkDescriptorSetLayoutCreateInfo vantix$plain(VkDescriptorSetLayoutCreateInfo info, int flags, Operation<VkDescriptorSetLayoutCreateInfo> set) { return set.call(info, Bound.wantsAll() ? 0 : flags); }
}
