package vantage.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.tweaks.Visuals;

/** How long your own swing looks (Held items). */
@Mixin(LivingEntity.class)
public abstract class SwingTimeMixin {
    @Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantage$swing(CallbackInfoReturnable<Integer> cir) {
        int game = cir.getReturnValueI(), now = Visuals.swing(this, game);
        if (now != game) cir.setReturnValue(now);
    }
}
