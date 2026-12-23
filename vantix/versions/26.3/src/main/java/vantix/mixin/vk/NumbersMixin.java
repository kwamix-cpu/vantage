package vantix.mixin.vk;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import org.lwjgl.vulkan.VK10;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vk.Bound;

/** Keeps the views {@link Bound} makes of a buffer with it. */
@Mixin(VulkanGpuBuffer.Direct.class)
public abstract class NumbersMixin implements Bound.Views {
    @Shadow @Final protected VulkanDevice device;

    @Unique private long[] vantix$views;

    @Override
    public long[] vantix$views() {
        if (vantix$views == null) vantix$views = Bound.roomForViews();
        return vantix$views;
    }

    @Inject(method = "destroy", at = @At("HEAD"))
    private void vantix$gone(CallbackInfo ci) {
        for (int i = 3; vantix$views != null && i < vantix$views.length && vantix$views[i] != 0L; i += 4) VK10.vkDestroyBufferView(device.vkDevice(), vantix$views[i], null);
        vantix$views = null;
    }
}
