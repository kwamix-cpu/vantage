package vantix.mixin;

import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.perf.Lightmaps;

/** Leaves the light texture as it is while it wouldn't look any different. */
@Mixin(Lightmap.class)
public abstract class LightmapMixin {
    @Unique private final Lightmaps vantix$last = new Lightmaps();

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vantix$same(LightmapRenderState s, CallbackInfo ci) {
        if (s.needsUpdate && vantix$last.add(s.blockFactor).add(s.skyFactor).add(s.nightVisionEffectIntensity).add(s.darknessEffectScale)
                .add(s.bossOverlayWorldDarkening).add(s.brightness).add(s.blockLightTint).add(s.skyLightColor).add(s.ambientColor)
                .add(s.nightVisionColor).same()) ci.cancel();
    }
}
