package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The writes don't need to be told, see {@link BufferFlagsMixin}. */
@Mixin(targets = "com.mojang.blaze3d.opengl.GlBuffer$Direct$1")
public abstract class BufferFlushMixin {
    @ModifyExpressionValue(method = "run", at = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/opengl/GlBuffer$Direct;mappingFlags:I"))
    private int vantix$untold(int flags) { return flags & ~16; }
}
