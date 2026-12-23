package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.perf.Performance;
import vantix.terrain.Seen;

/** Leaves out the particles in places that can't be seen. */
@Mixin(QuadParticleGroup.class)
public abstract class ParticleSeenMixin {
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/culling/Frustum;pointInFrustum(DDD)Z"))
    private boolean vantix$seen(Frustum view, double x, double y, double z, Operation<Boolean> onScreen) {
        return onScreen.call(view, x, y, z) && (!Performance.hidesParticles() || Seen.at(x, y, z));
    }
}
