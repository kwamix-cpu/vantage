package vantix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spark measures all the time in case someone asks, which costs frames. It still does when asked. */
@Pseudo
@Mixin(targets = "me.lucko.spark.common.sampler.BackgroundSamplerManager", remap = false)
public abstract class SparkRestMixin {
    @Inject(method = "initialise", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void vantix$rest(CallbackInfo ci) { ci.cancel(); }
}
