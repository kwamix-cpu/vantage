package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.draw.Texels;

/** See {@link Texels}. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
public abstract class TexelsMixin {
    @WrapWithCondition(method = "setupDraw", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glBindTexture(II)V"))
    private boolean vantix$bound(int kind, int texture) {
        Texels.bound(kind, texture);
        return true;
    }

    @WrapWithCondition(method = "setupDraw", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL33C;glTexBuffer(III)V"))
    private boolean vantix$put(int kind, int format, int buffer) { return Texels.put(buffer); }
}
