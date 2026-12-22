package vantix.mixin;

import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleLimit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import vantix.particle.LimitCount;

@Mixin(ParticleEngine.class)
public interface ParticleCountMixin extends LimitCount {
    @Override @Invoker("updateCount") void vantix$count(ParticleLimit limit, int change);
}
