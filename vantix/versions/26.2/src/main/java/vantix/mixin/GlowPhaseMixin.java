package vantix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import vantix.draw.Glow;

/** Tells {@link Glow} when the glowing things are drawn. */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public abstract class GlowPhaseMixin {
    @Inject(method = "executeOutline", at = @At("HEAD"))
    private void vantix$start(CallbackInfo ci) { Glow.drawing = true; }

    @Inject(method = "executeOutline", at = @At("RETURN"))
    private void vantix$end(CallbackInfo ci) { Glow.drawing = false; }
}
