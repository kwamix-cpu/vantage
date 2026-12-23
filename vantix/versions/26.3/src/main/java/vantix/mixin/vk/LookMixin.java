package vantix.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.vk.Look;
import vantix.vk.Passes;

/** See {@link Look}. Whoever asks for the texture itself is going to use it past {@link Passes}. */
@Mixin(VulkanGpuTexture.class)
public abstract class LookMixin implements Look.Of, Passes.Image {
    @Shadow @Final private VulkanDevice device;
    @Shadow @Final private long vkImage;

    @Unique private final Look vantix$look = new Look();

    @Override public Look vantix$look() { return vantix$look; }
    @Override public long vantix$image() { return vkImage; }

    @Inject(method = "vkImage", at = @At("HEAD"))
    private void vantix$asked(CallbackInfoReturnable<Long> cir) { if (Passes.ON) ((Passes.Host) device.createCommandEncoder()).vantix$passes().asked((VulkanGpuTexture) (Object) this); }
}
