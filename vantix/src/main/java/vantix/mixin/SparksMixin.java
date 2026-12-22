package vantix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.look.Shown;

@Mixin(targets = "net.minecraft.client.particle.FireworkParticles$Starter")
public abstract class SparksMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void vantix$none(CallbackInfo ci) { if (!Shown.sparks()) ci.cancel(); }
}
