package vantix.mixin.with.sodium_extra;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.perf.FrameTimes;

/** Sodium Extra keeps a list of all frames and sorts it a few times over, also while its counter is off. This is done while somebody looks at it, and with less work. */
@Pseudo
@Mixin(targets = "me.flashyreese.mods.sodiumextra.client.FrameCounter", remap = false)
public abstract class FrameTimesMixin {
    @Shadow private double cachedSmoothFps, cachedAverageFps, cachedOnePercentLowFps, cachedPointOnePercentLowFps;
    @Unique private FrameTimes vantix$times;
    @Unique private long vantix$asked;
    @Unique private boolean vantix$looked;

    @Inject(method = {"getSmoothFps", "getAverageFps", "getOnePercentLowFps", "getPointOnePercentLowFps"}, at = @At("HEAD"), require = 4, expect = 4, remap = false)
    private void vantix$asked(CallbackInfoReturnable<Integer> cir) { vantix$looked = true; }

    @Inject(method = "onFrame", at = @At("HEAD"), cancellable = true, remap = false)
    private void vantix$frame(CallbackInfo ci) {
        ci.cancel();
        long now = System.nanoTime();
        if (vantix$times == null) vantix$times = new FrameTimes();
        if (vantix$looked) {
            vantix$looked = false;
            vantix$asked = now;
        } else if (vantix$asked == 0 || now - vantix$asked > 2_000_000_000L) {
            vantix$times.rest();
            return;
        }
        if (!vantix$times.frame(now)) return;
        cachedSmoothFps = vantix$times.now;
        cachedAverageFps = vantix$times.average;
        cachedOnePercentLowFps = vantix$times.low1;
        cachedPointOnePercentLowFps = vantix$times.low01;
    }
}
