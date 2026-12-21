package vantage.mixin;

import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.tweaks.Tweaks;

/** The time of day you see (Tweaks page). On 26.3 each of the client's world clocks answers for itself. */
@Mixin(ClientClockManager.ClientClockInstance.class)
public abstract class TimeMixin {
    @Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantage$time(CallbackInfoReturnable<Long> cir) {
        long t = cir.getReturnValueJ();
        long s = Tweaks.dayTicks(t);
        if (s != t) cir.setReturnValue(s);
    }
}
