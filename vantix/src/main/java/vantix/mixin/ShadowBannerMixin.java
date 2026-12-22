package vantix.mixin;

import net.minecraft.client.renderer.blockentity.BannerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.still.Shaders;

/** A banner's patterns are the same shape as its cloth, so one of them is enough for the shadow. */
@Mixin(BannerRenderer.class)
public abstract class ShadowBannerMixin {
    @Inject(method = "submitPatternLayer", at = @At("HEAD"), cancellable = true)
    private static void vantix$noPatterns(CallbackInfo ci) { if (Shaders.plainShadows()) ci.cancel(); }
}
