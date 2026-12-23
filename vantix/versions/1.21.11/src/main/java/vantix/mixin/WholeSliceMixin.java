package vantix.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** All of a buffer is always the same part of it, so it's made once. */
@Mixin(GpuBuffer.class)
public abstract class WholeSliceMixin {
    @Unique private @Nullable GpuBufferSlice vantix$all;

    @Inject(method = "slice()Lcom/mojang/blaze3d/buffers/GpuBufferSlice;", at = @At("HEAD"), cancellable = true)
    private void vantix$all(CallbackInfoReturnable<GpuBufferSlice> cir) {
        if (vantix$all != null) cir.setReturnValue(vantix$all);
    }

    @Inject(method = "slice()Lcom/mojang/blaze3d/buffers/GpuBufferSlice;", at = @At("RETURN"))
    private void vantix$keep(CallbackInfoReturnable<GpuBufferSlice> cir) { vantix$all = cir.getReturnValue(); }
}
