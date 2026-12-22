package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Lag;

@Mixin(CrossbowItem.class)
abstract class CrossbowMixin {
    @ModifyReturnValue(method = "getPowerForTime", at = @At("RETURN"))
    private static float vantix$drawn(float power, int ticks, ItemStack bow, LivingEntity who) {
        return power >= 1 || !Lag.slow() || who.level().isClientSide() ? power : Math.min(1, Lag.progress(power));
    }
}
