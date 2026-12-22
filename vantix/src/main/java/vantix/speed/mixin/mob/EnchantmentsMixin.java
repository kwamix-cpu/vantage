package vantix.speed.mixin.mob;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Worn;

/** A mob that wears nothing has no enchantments to go through. */
@Mixin(EnchantmentHelper.class)
abstract class EnchantmentsMixin {
    @Inject(method = "runIterationOnEquipment", at = @At("HEAD"), cancellable = true)
    private static void vantix$none(LivingEntity who, @org.spongepowered.asm.mixin.injection.Coerce Object each, CallbackInfo ci) {
        if (((Worn) who).vantix$nothing()) ci.cancel();
    }
}
