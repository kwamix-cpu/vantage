package vantix.speed.mixin.move;

import net.minecraft.world.entity.InsideBlockEffectApplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.InsideNotes;

/** The game empties a dozen lists for every entity and tick, even when no block did anything. */
@Mixin(InsideBlockEffectApplier.StepBasedCollector.class)
abstract class InsideEffectsMixin implements InsideNotes {
    @Unique private boolean vantix$some;

    @Override public boolean vantix$waiting() { return vantix$some; }

    @Inject(method = {"apply", "runBefore", "runAfter"}, at = @At("HEAD"))
    private void vantix$add(CallbackInfo ci) { vantix$some = true; }

    @Inject(method = "flushStep", at = @At("HEAD"), cancellable = true)
    private void vantix$flush(CallbackInfo ci) {
        if (vantix$some) vantix$some = false;
        else ci.cancel();
    }
}
