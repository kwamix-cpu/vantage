package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import vantix.perf.Performance;

/** A particle looks up the light where it is once a tick, not once a frame. */
@Mixin(Particle.class)
public abstract class ParticleLightMixin {
    @Unique private int vantix$light, vantix$tick = -1;

    @WrapMethod(method = "getLightCoords")
    private int vantix$light(float part, Operation<Integer> game) {
        int now = Performance.ticks();
        if (vantix$tick != now) {
            vantix$light = game.call(part);
            vantix$tick = now;
        }
        return vantix$light;
    }
}
