package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.audio.Library;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.SoundDevice;

/** The game still stops every sound and gives its places back, but the speakers and their settings stay: see {@link SoundDevice}. */
@Mixin(Library.class)
public abstract class SoundDeviceMixin {
    @Shadow private long currentDevice;
    @Shadow private long context;

    @Shadow public abstract boolean isCurrentDeviceDisconnected();

    @Unique private boolean vantix$stays;

    @Inject(method = "cleanup", at = @At("HEAD"))
    private void vantix$ask(CallbackInfo ci) { vantix$stays = context != 0 && currentDevice != 0 && SoundDevice.stays() && !isCurrentDeviceDisconnected(); }

    @WrapOperation(method = "cleanup", at = @At(value = "INVOKE", target = "Lorg/lwjgl/openal/ALC10;alcDestroyContext(J)V", remap = false))
    private void vantix$settings(long context, Operation<Void> close) { if (!vantix$stays) close.call(context); }

    @WrapOperation(method = "cleanup", at = @At(value = "INVOKE", target = "Lorg/lwjgl/openal/ALC10;alcCloseDevice(J)Z", remap = false))
    private boolean vantix$device(long device, Operation<Boolean> close) { return vantix$stays || close.call(device); }

    @Inject(method = "init", at = @At("HEAD"), cancellable = true)
    private void vantix$open(CallbackInfo ci) {
        SoundDevice.opened(vantix$stays);
        if (!vantix$stays) return;
        vantix$stays = false;
        AL10.alGetError();
        ALC10.alcGetError(currentDevice);
        ci.cancel();
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void vantix$opened(CallbackInfo ci) { SoundDevice.opened(true); }
}
