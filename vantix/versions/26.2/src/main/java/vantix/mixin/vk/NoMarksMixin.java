package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vulkan.VulkanBackend;
import com.mojang.blaze3d.vulkan.VulkanPhysicalDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** On AMD and NVIDIA cards the game leaves a mark at every step, to say in a crash report how far the card got. That costs time in every picture. */
@Mixin(VulkanBackend.class)
public abstract class NoMarksMixin {
    @WrapOperation(method = "createDevice", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vulkan/VulkanPhysicalDevice;hasDeviceExtension(Ljava/lang/String;)Z"))
    private boolean vantix$none(VulkanPhysicalDevice card, String extra, Operation<Boolean> has) {
        boolean marks = extra.equals("VK_AMD_buffer_marker") || extra.equals("VK_NV_device_diagnostic_checkpoints");
        return (!marks || Boolean.getBoolean("vantix.marks")) && has.call(card, extra);
    }
}
