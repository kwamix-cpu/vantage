package vantage.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.perf.Performance;

/**
 * Skips drawing far mobs and objects, and ones behind walls (Performance page). Players and projectiles always draw.
 * Matched by name: 26.3 added a parameter to this method, and with the full signature this quietly did nothing there.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityCullMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$cull(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Entity entity, @Local(argsOnly = true, ordinal = 0) double x,
                              @Local(argsOnly = true, ordinal = 1) double y, @Local(argsOnly = true, ordinal = 2) double z) {
        if (!Performance.shouldRender(entity, x, y, z)) cir.setReturnValue(false);
    }
}
