package vantix.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.config.Looks;
import vantix.look.Shown;

/** Only the kinds of particles you want. */
@Mixin(ParticleEngine.class)
public abstract class ParticleKindMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void vantix$kind(ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        if (!Shown.particle(particle.getType())) cir.setReturnValue(null);
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void vantix$any(Particle particle, CallbackInfo ci) { if (!Looks.Particles.ALL.on()) ci.cancel(); }
}
