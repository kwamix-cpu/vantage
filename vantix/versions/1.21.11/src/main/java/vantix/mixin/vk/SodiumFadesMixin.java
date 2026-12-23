package vantix.mixin.vk;

import net.caffeinemc.mods.sodium.client.gl.buffer.GlBufferStreamer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.vulkan.Gpu;

/** Sodium counts on new memory being empty. With Vulkan there can be anything in it, so the zeros are sent too. */
@Mixin(value = GlBufferStreamer.class, remap = false)
public abstract class SodiumFadesMixin {
    @Shadow private boolean requiresFlush;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void vantix$zeros(CallbackInfo ci) { if (Gpu.now() != null) requiresFlush = true; }
}
