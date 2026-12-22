package vantix.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

/** The splashes of rain; you still hear it. */
@Mixin(ClientLevel.class)
public abstract class RainSplashMixin {
    @WrapWithCondition(method = "tickWeatherEffects", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private boolean vantix$splash(ClientLevel level, ParticleOptions particle, double x, double y, double z, double dx, double dy, double dz) {
        return Looks.Particles.RAIN.on();
    }
}
