package vantix.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.perf.Performance;

/** Hides nametags past the distance you picked. */
@Mixin(EntityRenderer.class)
public abstract class NametagMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantix$far(Entity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (!Performance.nametagInRange(entity, distance)) cir.setReturnValue(false);
    }
}
