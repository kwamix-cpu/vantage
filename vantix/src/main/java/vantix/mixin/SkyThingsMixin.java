package vantix.mixin;

import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;

@Mixin(SkyRenderer.class)
public abstract class SkyThingsMixin {
    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void vantix$noSun(CallbackInfo ci) { if (!Looks.Sky.SUN.on()) ci.cancel(); }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void vantix$noMoon(CallbackInfo ci) { if (!Looks.Sky.MOON.on()) ci.cancel(); }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void vantix$noStars(CallbackInfo ci) { if (!Looks.Sky.STARS.on()) ci.cancel(); }
}
