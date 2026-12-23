package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A key bind without a key is never down. Asking the system about it only fills the log with errors. */
@Mixin(InputConstants.class)
public abstract class NoKeyMixin {
    @Inject(method = "isKeyDown", at = @At("HEAD"), cancellable = true)
    private static void vantix$none(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) int key) {
        if (key < 0) cir.setReturnValue(false);
    }
}
