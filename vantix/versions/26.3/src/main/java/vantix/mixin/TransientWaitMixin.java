package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * On old drivers the game writes a new picture's data over the last one's while that may still be drawn. Two pictures can
 * be on their way at once, so what a picture used is free one picture later than the game thinks.
 */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlTransientMemory$Fallback")
public abstract class TransientWaitMixin {
    @Shadow @Final private com.mojang.renderpearl.backend.util.TransientBlockAllocator<?> blockAllocator;

    @Unique private @Nullable Runnable vantix$last;

    @WrapOperation(method = "rotate", at = @At(value = "INVOKE", target = "Ljava/lang/Runnable;run()V"))
    private void vantix$later(Runnable free, Operation<Void> run) {
        Runnable last = vantix$last;
        vantix$last = free;
        if (last != null) run.call(last);
    }

    /** The game leaves the memory of the last ones behind. */
    @Inject(method = "close", at = @At("RETURN"))
    private void vantix$close(CallbackInfo ci) {
        if (vantix$last != null) vantix$last.run();
        vantix$last = null;
        blockAllocator.close();
    }
}
