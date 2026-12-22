package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;

/** The pieces of blocks that break. */
@Mixin(ClientLevel.class)
public abstract class BreakingMixin {
    @Inject(method = "addDestroyBlockEffect", at = @At("HEAD"), cancellable = true)
    private void vantix$broken(CallbackInfo ci) { if (!Looks.Particles.BREAK.on()) ci.cancel(); }

    // the sound of it is played elsewhere, so only the particle is left out
    @WrapWithCondition(method = {"addBreakingBlockEffect", "addBreakingParticles"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;add(Lnet/minecraft/client/particle/Particle;)V"))
    private boolean vantix$breaking(ParticleEngine engine, Particle particle) { return Looks.Particles.BREAKING.on(); }
}
