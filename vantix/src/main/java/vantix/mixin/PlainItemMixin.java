package vantix.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An item without enchantments has none to go through. */
@Mixin(EnchantmentHelper.class)
public abstract class PlainItemMixin {
    @Inject(method = "runIterationOnItem", at = @At("HEAD"), cancellable = true)
    private static void vantix$none(CallbackInfo ci, @Local(argsOnly = true) ItemStack item) { if (!item.isEnchanted()) ci.cancel(); }
}
