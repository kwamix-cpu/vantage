package vantix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Glow;

/** Another mod may draw a glowing thing by hand, and then nobody knows how big it is. */
@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedGroup")
public abstract class GlowGroupMixin {
    @Inject(method = "execute", at = @At("HEAD"))
    private void vantix$start(CallbackInfo ci) { Glow.told = false; }

    @Inject(method = "execute", at = @At("RETURN"))
    private void vantix$end(CallbackInfo ci) {
        if (Glow.drawing && !Glow.told) Glow.whole();
    }
}
