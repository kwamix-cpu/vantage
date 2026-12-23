package vantix.mixin;

import com.google.common.collect.EvictingQueue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.particle.LimitCount;

import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;

/**
 * With as many particles as there can be, every new one made an old one vanish in the middle of its way. From three
 * quarters on fewer and fewer new ones get in instead, as later versions of the game have it.
 */
@Mixin(ParticleGroup.class)
public abstract class ParticleRoomMixin {
    @Shadow @Final protected Queue<Particle> particles;
    @Shadow @Final protected ParticleEngine engine;

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void vantix$room(Particle particle, CallbackInfo ci) {
        if (!(particles instanceof EvictingQueue<Particle> all)) return;
        int free = all.remainingCapacity(), last = (all.size() + free) / 4;
        if (free > last || free > ThreadLocalRandom.current().nextInt(last + 1)) return;
        ci.cancel();
        particle.getParticleLimit().ifPresent(limit -> ((LimitCount) engine).vantix$count(limit, -1));
    }
}
