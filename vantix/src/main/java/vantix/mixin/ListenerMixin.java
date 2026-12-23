package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.audio.Library;
import com.mojang.blaze3d.audio.Listener;
import com.mojang.blaze3d.audio.ListenerTransform;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundEngineExecutor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The sound thread hears where you are only when that changed, and only of the newest place when it's behind. The game sends it
 * for every frame. Whether the headphones are still plugged in is asked twice a second instead of every tick.
 */
@Mixin(SoundEngine.class)
public abstract class ListenerMixin {
    @Shadow @Final private Listener listener;
    @Unique private final AtomicReference<ListenerTransform> vantix$next = new AtomicReference<>();
    @Unique private ListenerTransform vantix$sent;
    @Unique private int vantix$asked;

    @WrapOperation(method = "updateSource", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngineExecutor;execute(Ljava/lang/Runnable;)V"))
    private void vantix$place(SoundEngineExecutor thread, Runnable each, Operation<Void> run, @Local ListenerTransform place) {
        if (place.equals(vantix$sent)) return;
        vantix$sent = place;
        if (vantix$next.getAndSet(place) != null) return; // still on its way, and it takes the newest place
        run.call(thread, (Runnable) () -> {
            ListenerTransform newest = vantix$next.getAndSet(null);
            if (newest != null) listener.setTransform(newest);
        });
    }

    /** Both of these drop what the sound thread still had to do. */
    @Inject(method = {"loadLibrary", "stopAll"}, at = @At("RETURN"))
    private void vantix$again(CallbackInfo ci) {
        vantix$sent = null;
        vantix$next.set(null);
    }

    @WrapOperation(method = "shouldChangeDevice", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/audio/Library;isCurrentDeviceDisconnected()Z"))
    private boolean vantix$unplugged(Library library, Operation<Boolean> ask) {
        return ++vantix$asked % 10 == 0 && ask.call(library);
    }
}
