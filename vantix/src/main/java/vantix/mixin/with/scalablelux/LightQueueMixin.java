package vantix.mixin.with.scalablelux;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import vantix.perf.LightSpread;

/** The light of your own game, not that of a world. Its loop ends when there's no next part, and what's still there stays for later. */
@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightInterface$SimpleLightQueue", remap = false)
public abstract class LightQueueMixin {
    @Inject(method = "removeFirstTask", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void vantix$later(CallbackInfoReturnable<Object> cir) { if (LightSpread.waits()) cir.setReturnValue(null); }
}
