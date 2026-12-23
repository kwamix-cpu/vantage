package vantix.mixin.vk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.Passes;
import vantix.vk.Rendering;

/** Making a view doesn't touch the texture yet, see {@link Passes#asked}. */
@Mixin(VulkanGpuTextureView.class)
public abstract class ViewMixin {
    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private long vkImageView;
    @Shadow private boolean closed;

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanGpuTexture;vkImage()J"))
    private long vantix$only(VulkanGpuTexture texture, Operation<Long> image) { return ((Passes.Image) texture).vantix$image(); }

    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$gone(CallbackInfo ci) { if (!closed) Rendering.gone(device, vkImageView); }
}
