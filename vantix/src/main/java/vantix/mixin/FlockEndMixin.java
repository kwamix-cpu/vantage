package vantix.mixin;

import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.particle.Flock;

@Mixin(value = ParticleEngine.class, priority = 900)
public abstract class FlockEndMixin {
    @Inject(method = {"tick", "extract", "setLevel", "clearParticles"}, at = @At("HEAD"))
    private void vantix$finish(CallbackInfo ci) { Flock.finish(); }

    @Inject(method = "countParticles", at = @At("HEAD"))
    private void vantix$finish(CallbackInfoReturnable<String> cir) { Flock.finish(); }
}
