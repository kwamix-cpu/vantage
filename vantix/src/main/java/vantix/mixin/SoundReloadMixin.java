package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.SoundDevice;

/** Tells {@link SoundDevice} why the sounds are loaded again. */
@Mixin(SoundEngine.class)
public abstract class SoundReloadMixin {
    @WrapMethod(method = "reload")
    private void vantix$again(Operation<Void> reload) {
        SoundDevice.loading(true);
        try {
            reload.call();
        } finally {
            SoundDevice.loading(false);
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;reload()V"))
    private void vantix$other(SoundEngine engine, Operation<Void> reload) {
        SoundDevice.changing(true);
        try {
            reload.call(engine);
        } finally {
            SoundDevice.changing(false);
        }
    }
}
