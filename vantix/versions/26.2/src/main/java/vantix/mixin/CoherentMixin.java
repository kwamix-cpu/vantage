package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.opengl.GlConst;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Memory shared with the graphics card that it sees at once, so the game doesn't have to tell it of every write. */
@Mixin(GlConst.class)
public abstract class CoherentMixin {
    @ModifyReturnValue(method = "bufferUsageToGlFlag", at = @At("RETURN"))
    private static int vantix$coherent(int flags) { return (flags & 64) == 0 ? flags : flags | 128; }
}
