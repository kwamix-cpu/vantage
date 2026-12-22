package vantix.speed.mixin.lag;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Lag;

/** Falling asleep. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @Shadow private int sleepCounter;

    @Inject(method = "tick", at = @At("HEAD"))
    private void vantix$sleep(CallbackInfo ci) {
        int extra = Lag.extra();
        Player me = (Player) (Object) this;
        if (extra > 0 && me.isSleeping() && !me.level().isClientSide()) sleepCounter = Math.min(100, sleepCounter + extra);
    }
}
