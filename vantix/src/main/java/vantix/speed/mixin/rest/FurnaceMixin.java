package vantix.speed.mixin.rest;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Rests;

/** A furnace that is out and has nothing to burn or nothing to smelt. */
@Mixin(AbstractFurnaceBlockEntity.class)
abstract class FurnaceMixin {
    @Shadow protected NonNullList<ItemStack> items;
    @Shadow int litTimeRemaining, cookingTimer;

    @Inject(method = "serverTick", at = @At("RETURN"))
    private static void vantix$done(CallbackInfo ci, @Local(argsOnly = true) AbstractFurnaceBlockEntity entity) {
        FurnaceMixin me = (FurnaceMixin) (Object) entity;
        if (me.litTimeRemaining <= 0 && me.cookingTimer <= 0 && (me.items.get(0).isEmpty() || me.items.get(1).isEmpty())) ((Rests) entity).vantix$rest();
    }
}
