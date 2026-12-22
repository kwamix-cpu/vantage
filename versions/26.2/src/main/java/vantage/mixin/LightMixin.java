package vantage.mixin;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.tweaks.Visuals;

/** Fullbright: the night vision light without the effect, and no pulsing dark. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightMixin {
    @Inject(method = "extract", at = @At("TAIL"), require = 0)
    private void vantage$bright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
        if (!state.needsUpdate) return;
        float bright = Visuals.fullbright();
        if (bright <= 0) return;
        state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, bright);
        state.darknessEffectScale = 0;
    }
}
