package vantix.mixin.with.particle_core;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.BiConsumer;

/** Particle Core only starts to move particles on other cores from a few thousand on, and has the game wait for them. {@link vantix.particle.Flock} does it here too. */
@Mixin(value = ParticleEngine.class, priority = 200_000)
public abstract class ParticlesOwnWayMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Ljava/util/Map;forEach(Ljava/util/function/BiConsumer;)V", remap = false))
    private void vantix$ownWay(Map<Object, Object> groups, BiConsumer<Object, Object> move, Operation<Void> its) { groups.forEach(move); }
}
