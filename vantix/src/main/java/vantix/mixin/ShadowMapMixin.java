package vantix.mixin;

import net.minecraft.client.renderer.MapRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.still.Shaders;

/** A map lies flat in its frame, which has the shadow. */
@Mixin(MapRenderer.class)
public abstract class ShadowMapMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vantix$noMap(CallbackInfo ci) { if (Shaders.plainShadows()) ci.cancel(); }
}
