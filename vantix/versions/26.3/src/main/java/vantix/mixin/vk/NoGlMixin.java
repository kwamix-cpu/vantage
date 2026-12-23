package vantix.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.NoGl;

/** See {@link NoGl}. */
@Mixin(VulkanDevice.class)
public abstract class NoGlMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void vantix$noGl(CallbackInfo ci) {
        var about = ((VulkanDevice) (Object) this).getDeviceInfo();
        NoGl.start(about.vendorName(), about.name(), about.driverInfo(), about.limits().maxTextureSize());
    }
}
