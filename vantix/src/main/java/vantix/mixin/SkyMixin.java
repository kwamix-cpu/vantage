package vantix.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;

@Mixin(LevelRenderer.class)
public abstract class SkyMixin {
    @Inject(method = "addSkyPass", at = @At("HEAD"), cancellable = true)
    private void vantix$noSky(CallbackInfo ci) { if (!Looks.Sky.SKY.on()) ci.cancel(); }
}
