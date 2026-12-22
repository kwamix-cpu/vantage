package vantix.speed.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Worn;

import java.util.Map;

/** No need to list what changed when a mob wears the same as before. */
@Mixin(LivingEntity.class)
abstract class WornChangesMixin {
    @Shadow @Final private Map<EquipmentSlot, ItemStack> lastEquipmentItems;

    @WrapMethod(method = "collectEquipmentChanges")
    private @Nullable Map<EquipmentSlot, ItemStack> vantix$changes(Operation<Map<EquipmentSlot, ItemStack>> game) {
        return ((Worn) this).vantix$same(lastEquipmentItems) ? null : game.call();
    }
}
