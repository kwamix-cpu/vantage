package vantix.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.perf.Performance;

/** Hides nametags past the distance you picked; players and mobs decide theirs here. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingNametagMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantix$far(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (!Performance.nametagInRange(entity, distance)) cir.setReturnValue(false);
    }
}
