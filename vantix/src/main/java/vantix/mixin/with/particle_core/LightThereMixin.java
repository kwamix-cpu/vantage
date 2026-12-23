package vantix.mixin.with.particle_core;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** Particles in the same place look the light up together, and the cores wait for each other over it. Most of the time it's there already. */
@Mixin(value = Particle.class, priority = 1200)
public abstract class LightThereMixin {
    @Dynamic("Particle Core adds it")
    @WrapOperation(method = "particle_core_tickLightUpdate", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/ConcurrentHashMap;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;", remap = false), require = 0, remap = false)
    private Object vantix$there(ConcurrentHashMap<Object, Object> lights, Object where, Function<Object, Object> look, Operation<Object> game) {
        Object light = lights.get(where);
        if (light == null) lights.put(where, light = look.apply(where));
        return light;
    }
}
