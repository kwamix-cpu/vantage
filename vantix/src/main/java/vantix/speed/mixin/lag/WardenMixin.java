package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.monster.warden.WardenAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Lag;

/** How long a warden stays up. */
@Mixin(WardenAi.class)
abstract class WardenMixin {
    @ModifyExpressionValue(method = "setDigCooldown", at = @At(value = "CONSTANT", args = "longValue=1200"))
    private static long vantix$stay(long time) { return Lag.ticks((int) time); }
}
