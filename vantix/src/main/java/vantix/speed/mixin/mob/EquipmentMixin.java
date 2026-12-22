package vantix.speed.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import vantix.speed.Worn;

import java.util.EnumMap;

@Mixin(EntityEquipment.class)
abstract class EquipmentMixin implements Worn {
    @Shadow @Final private EnumMap<EquipmentSlot, ItemStack> items;

    @Override public boolean vantix$nothing() { return items.isEmpty() && (Object) this.getClass() == EntityEquipment.class; }

    @WrapMethod(method = "get")
    private ItemStack vantix$get(EquipmentSlot slot, Operation<ItemStack> game) {
        ItemStack s = items.get(slot);
        return s == null ? ItemStack.EMPTY : s;
    }
}
