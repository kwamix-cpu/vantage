package vantix.mixin;

import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.still.Shaders;

/** The writing on a sign is flat on it, so it adds nothing to the sign's shadow. */
@Mixin(AbstractSignRenderer.class)
public abstract class ShadowSignMixin {
    @Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true)
    private void vantix$noText(CallbackInfo ci) { if (Shaders.plainShadows()) ci.cancel(); }
}
