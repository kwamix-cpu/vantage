package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.Minecraft;
import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every job handed to the game thread woke it, thousands of times while chunks load. One wake is enough until it looks at its
 * jobs again. A job is in the queue before the flag is read, and the flag is lowered before the queue is read, so none is missed.
 */
@Mixin(BlockableEventLoop.class)
public abstract class WakeOnceMixin {
    @Unique private volatile boolean vantix$woken;

    @WrapWithCondition(method = "schedule", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/LockSupport;unpark(Ljava/lang/Thread;)V"))
    private boolean vantix$wake(Thread thread) {
        if (!((Object) this instanceof Minecraft)) return true;
        if (vantix$woken) return false;
        vantix$woken = true;
        return true;
    }

    @Inject(method = "pollTask", at = @At("HEAD"))
    private void vantix$looking(CallbackInfoReturnable<Boolean> cir) {
        if (vantix$woken) vantix$woken = false;
    }
}
