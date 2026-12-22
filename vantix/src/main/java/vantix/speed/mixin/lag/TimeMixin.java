package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import vantix.speed.Lag;

/** The world's age, and with it all waiting redstone, water and commands, and how often plants grow. */
@Mixin(ServerLevel.class)
abstract class TimeMixin {
    @ModifyExpressionValue(method = "tickTime", at = @At(value = "CONSTANT", args = "longValue=1"))
    private long vantix$passed(long one) { return one + Lag.extra(); }

    @ModifyVariable(method = "tickChunk", at = @At("HEAD"), argsOnly = true)
    private int vantix$grow(int times) { return Lag.times(times); }
}
