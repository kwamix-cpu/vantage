package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import vantix.speed.Lag;

/** Day and night. */
@Mixin(ServerClockManager.class)
abstract class DayMixin {
    @WrapMethod(method = "tick")
    private void vantix$passed(Operation<Void> game) {
        for (int i = Lag.extra(); i >= 0; i--) game.call();
    }
}
