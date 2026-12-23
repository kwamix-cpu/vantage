package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.particle.Clear;

/** See {@link Clear}. */
@Mixin(Particle.class)
public abstract class ClearWayMixin {
    @Shadow @Final protected ClientLevel level;

    @Shadow public abstract AABB getBoundingBox();

    @ModifyExpressionValue(method = "move(DDD)V", at = @At(value = "FIELD", target = "Lnet/minecraft/client/particle/Particle;hasPhysics:Z"))
    private boolean vantix$bumps(boolean solid, @Local(argsOnly = true, ordinal = 0) double x, @Local(argsOnly = true, ordinal = 1) double y, @Local(argsOnly = true, ordinal = 2) double z) {
        return solid && !Clear.way(level, getBoundingBox(), x, y, z);
    }
}
