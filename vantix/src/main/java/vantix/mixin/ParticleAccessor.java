package vantix.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccessor {
    @Accessor("x") double vantix$x();
    @Accessor("y") double vantix$y();
    @Accessor("z") double vantix$z();
}
