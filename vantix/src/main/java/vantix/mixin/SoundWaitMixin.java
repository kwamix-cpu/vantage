package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.CompletableFuture;

/** A new sound waits for the sound thread to find it a channel. That takes microseconds, but going to sleep for it cost far more. */
@Mixin(SoundEngine.class)
public abstract class SoundWaitMixin {
    @WrapOperation(method = "play", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/CompletableFuture;join()Ljava/lang/Object;"))
    private Object vantix$awake(CompletableFuture<?> channel, Operation<Object> sleep) {
        long start = System.nanoTime();
        while (!channel.isDone() && System.nanoTime() - start < 200_000) Thread.onSpinWait();
        return sleep.call(channel);
    }
}
