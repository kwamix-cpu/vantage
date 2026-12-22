package vantix.speed.mixin.rest;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.speed.Rests;

/** A brewing stand that did nothing on its turn won't on the next either, unless its contents change. */
@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingMixin {
    @Shadow private NonNullList<ItemStack> items;
    @Shadow int brewTime, fuel;
    @Shadow private boolean[] lastPotionCount;
    @Unique private boolean[] vantix$bottles;

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void vantix$before(CallbackInfo ci, @Local(argsOnly = true) BrewingStandBlockEntity entity, @Share("fuel") LocalIntRef fuel) {
        BrewingMixin me = (BrewingMixin) (Object) entity;
        fuel.set(me.brewTime == 0 ? me.fuel : Integer.MIN_VALUE);
        me.vantix$bottles = me.lastPotionCount;
    }

    @Inject(method = "serverTick", at = @At("RETURN"))
    private static void vantix$done(CallbackInfo ci, @Local(argsOnly = true) BrewingStandBlockEntity entity, @Share("fuel") LocalIntRef fuel) {
        BrewingMixin me = (BrewingMixin) (Object) entity;
        // with something to brew it stays awake, as reloading data packs can change what brews
        if (me.items.get(3).isEmpty() && me.brewTime == 0 && me.fuel == fuel.get() && me.lastPotionCount == me.vantix$bottles) ((Rests) entity).vantix$rest();
    }
}
