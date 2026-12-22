package vantix.speed.mixin.rest;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Rests;

/** A campfire with no food on it, or one that is out and cold. */
@Mixin(CampfireBlockEntity.class)
abstract class CampfireMixin {
    @Shadow @Final private NonNullList<ItemStack> items;
    @Shadow @Final private int[] cookingProgress;

    @Inject(method = "cookTick", at = @At("RETURN"))
    private static void vantix$cooked(CallbackInfo ci, @Local(argsOnly = true) CampfireBlockEntity entity) {
        for (ItemStack s : ((CampfireMixin) (Object) entity).items) {
            if (!s.isEmpty()) return;
        }
        ((Rests) entity).vantix$rest();
    }

    @Inject(method = "cooldownTick", at = @At("RETURN"))
    private static void vantix$cooled(CallbackInfo ci, @Local(argsOnly = true) CampfireBlockEntity entity) {
        for (int p : ((CampfireMixin) (Object) entity).cookingProgress) {
            if (p > 0) return;
        }
        ((Rests) entity).vantix$rest();
    }
}
