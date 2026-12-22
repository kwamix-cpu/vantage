package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Lag;

/** How long a bow was drawn, in time and not in the ticks the world got done. */
@Mixin(BowItem.class)
abstract class BowMixin {
    @ModifyExpressionValue(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
    private float vantix$drawn(float power, ItemStack bow, Level level, LivingEntity who, int left) {
        return power >= 1 || !Lag.slow() || level.isClientSide() ? power
                : BowItem.getPowerForTime(Math.round(Lag.progress(bow.getUseDuration(who) - left)));
    }
}
