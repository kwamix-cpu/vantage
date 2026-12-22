package vantage.mixin;

import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Armour stands decide their name by themselves, so "Hide far nametags" missed them (1.3.14-beta.7). */
@Mixin(ArmorStandRenderer.class)
public abstract class ArmorStandNameMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/decoration/ArmorStand;D)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantage$far(ArmorStand stand, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (!vantage.perf.Performance.nametagInRange(stand, distance)) cir.setReturnValue(false);
    }
}
