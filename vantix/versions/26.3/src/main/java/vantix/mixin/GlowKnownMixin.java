package vantix.mixin;

import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Glow;

/** What is drawn the game's usual way is measured. See {@link GlowGroupMixin}. */
@Mixin(RenderTypeFeatureRenderer.class)
public abstract class GlowKnownMixin {
    @Inject(method = "executeGroup", at = @At("HEAD"))
    private void vantix$known(CallbackInfo ci) { Glow.told = true; }
}
