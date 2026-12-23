package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.opengl.GlBuffer;
import com.mojang.blaze3d.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.OnDirectX;

/** See {@link CoherentMixin}. Without the shared memory, what was written is handed over when the game is done with it. */
@Mixin(GlBuffer.Direct.class)
public abstract class BufferFlagsMixin {
    @ModifyExpressionValue(method = "map", at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/opengl/GlBuffer$Direct;mappingFlags:I"))
    private int vantix$flags(int flags) {
        if ((flags & 2) != 0) {
            flags &= ~16;
            if (OnDirectX.is(() -> GlStateManager._getString(7937))) flags &= ~32;
        }
        return (flags & 64) == 0 ? flags : flags | 128;
    }
}
