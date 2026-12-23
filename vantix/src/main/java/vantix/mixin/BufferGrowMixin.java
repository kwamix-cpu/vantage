package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Big buffers grew by two megabytes at a time and were copied whole each time. They grow by half of their size. */
@Mixin(ByteBufferBuilder.class)
public abstract class BufferGrowMixin {
    @Shadow private long capacity;

    @ModifyExpressionValue(method = "ensureCapacity", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(JJ)J"))
    private long vantix$more(long step) { return Math.max(step, capacity / 2); }
}
