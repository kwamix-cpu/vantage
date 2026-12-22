package vantix.speed.mixin.look;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

/** Everybody near sees a map in a frame, so there's no need to go through their inventories for it first. */
@Mixin(MapItemSavedData.class)
abstract class MapMixin {
    @WrapOperation(method = "tickCarriedBy", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;contains(Ljava/util/function/Predicate;)Z", ordinal = 1))
    private boolean vantix$framed(Inventory inventory, Predicate<ItemStack> same, Operation<Boolean> game, @Local(argsOnly = true) ItemStack map) {
        return map.isFramed() || game.call(inventory, same);
    }
}
