package vantix.mixin;

import com.mojang.blaze3d.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Texels;
import vantix.draw.Told;

/** The numbers of what's deleted are given to something else later. */
@Mixin(GlStateManager.class)
public abstract class TexelsGoneMixin {
    @Inject(method = "_glDeleteBuffers", at = @At("HEAD"))
    private static void vantix$buffer(int buffer, CallbackInfo ci) {
        Texels.bufferGone(buffer);
        Told.forgetArrays();
    }

    @Inject(method = "_deleteTexture", at = @At("HEAD"))
    private static void vantix$texture(int texture, CallbackInfo ci) { Texels.textureGone(texture); }
}
