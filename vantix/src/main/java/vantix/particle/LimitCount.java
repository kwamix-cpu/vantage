package vantix.particle;

import net.minecraft.core.particles.ParticleLimit;

/** How many particles of a limited kind there are. On the game's particle engine. */
public interface LimitCount {
    void vantix$count(ParticleLimit limit, int change);
}
