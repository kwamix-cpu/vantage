package vantix.mixin.with.scalablelux;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import vantix.perf.LightSpread;
import vantix.perf.Performance;

@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightInterface", remap = false)
public abstract class LightSpreadMixin {
    @Shadow public abstract boolean hasUpdates();

    @Inject(method = "propagateChanges", at = @At("HEAD"), require = 0, remap = false)
    private void vantix$begin(CallbackInfo ci) { if (Performance.onMain()) LightSpread.begin(); }

    @Inject(method = "propagateChanges", at = @At("RETURN"), require = 0, remap = false)
    private void vantix$end(CallbackInfo ci) { if (Performance.onMain()) LightSpread.end(hasUpdates()); }
}
