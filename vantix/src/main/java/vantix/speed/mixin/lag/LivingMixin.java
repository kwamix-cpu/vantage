package vantix.speed.mixin.lag;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Lag;

/** Potion effects, eating and drinking, and the half second between two hits. */
@Mixin(LivingEntity.class)
abstract class LivingMixin {
    @Shadow protected ItemStack useItem;
    @Shadow protected int useItemRemaining;

    @Shadow public abstract boolean isDeadOrDying();

    @Shadow public abstract boolean isUsingItem();

    @WrapMethod(method = "tickEffects")
    private void vantix$effects(Operation<Void> game) {
        game.call();
        if (((LivingEntity) (Object) this).level().isClientSide()) return;
        for (int i = Lag.extra(); i > 0 && !isDeadOrDying(); i--) game.call();
    }

    @WrapMethod(method = "startUsingItem")
    private void vantix$eat(InteractionHand hand, Operation<Void> game) {
        boolean already = isUsingItem();
        game.call(hand);
        if (already || !Lag.slow() || !isUsingItem() || ((LivingEntity) (Object) this).level().isClientSide()) return;
        if (useItem.has(DataComponents.CONSUMABLE) && !useItem.useOnRelease()) useItemRemaining = Lag.ticks(useItemRemaining);
    }

    /** The game counts down from 20 and lets the next hit through from 10 on. */
    @ModifyExpressionValue(method = "hurtServer", at = @At(value = "CONSTANT", args = "floatValue=10.0", ordinal = 0))
    private float vantix$again(float ten) { return 20 - Lag.ticks(20 - ten); }
}
