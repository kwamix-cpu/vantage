package vantix.speed.mixin.lag;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Lag;

@Mixin(ItemEntity.class)
abstract class PickupMixin {
    @Shadow private int pickupDelay;

    @Inject(method = "tick", at = @At("HEAD"))
    private void vantix$sooner(CallbackInfo ci) {
        int extra = Lag.extra();
        // 32767 is never
        if (extra == 0 || pickupDelay <= 0 || pickupDelay == 32767 || ((ItemEntity) (Object) this).level().isClientSide()) return;
        pickupDelay = Math.max(0, pickupDelay - extra);
    }
}
