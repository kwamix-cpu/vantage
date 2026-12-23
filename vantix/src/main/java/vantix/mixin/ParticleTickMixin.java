package vantix.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleGroup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.particle.Flock;
import vantix.particle.LimitCount;

import net.minecraft.client.particle.ParticleEngine;
import java.util.Queue;

/**
 * The game takes each particle that has ended out of the middle of its list, which moves all those after it. Here every
 * particle is taken from the front and put back at the end if it's still there, so the order stays and nothing else moves.
 */
@Mixin(ParticleGroup.class)
public abstract class ParticleTickMixin<P extends Particle> implements Flock.Group {
    @Shadow @Final protected Queue<P> particles;
    @Shadow @Final protected ParticleEngine engine;
    @Shadow private void tickParticle(Particle particle) {}

    @Inject(method = "tickParticles", at = @At("HEAD"), cancellable = true)
    private void vantix$tick(CallbackInfo ci) {
        ci.cancel();
        if (Flock.take(this, particles)) return;
        for (int left = particles.size(); left > 0; left--) {
            P p = particles.poll();
            if (p == null) return;
            tickParticle(p);
            if (p.isAlive()) particles.add(p);
            else p.getParticleLimit().ifPresent(limit -> ((LimitCount) engine).vantix$count(limit, -1));
        }
    }

    @Override public void vantix$move(Particle particle) { tickParticle(particle); }

    @Override public void vantix$sweep() {
        for (int left = particles.size(); left > 0; left--) {
            P p = particles.poll();
            if (p == null) return;
            if (p.isAlive()) particles.add(p);
            else p.getParticleLimit().ifPresent(limit -> ((LimitCount) engine).vantix$count(limit, -1));
        }
    }
}
