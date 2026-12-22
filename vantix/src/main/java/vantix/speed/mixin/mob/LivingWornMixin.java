package vantix.speed.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import vantix.speed.Overrides;
import vantix.speed.Worn;

import java.util.Map;

/** Each tick the game compares all a mob wears with what it wore before. Most wear nothing, or the same as before. */
@Mixin(LivingEntity.class)
abstract class LivingWornMixin implements Worn {
    @Shadow @Final protected EntityEquipment equipment;
    /** 0 before anyone asked, 1 when what it wears is kept the usual way, 2 when not. */
    @Unique private byte vantix$usual;
    @Unique private boolean vantix$bareBefore;

    @Shadow public abstract ItemStack getItemBySlot(EquipmentSlot slot);

    @Override
    public boolean vantix$nothing() {
        if (vantix$usual == 0) vantix$usual = (byte) (Overrides.dressed((LivingEntity) (Object) this) ? 2 : 1);
        return vantix$usual == 1 && ((Worn) equipment).vantix$nothing();
    }

    @WrapMethod(method = "collectEquipmentChanges")
    private @Nullable Map<EquipmentSlot, ItemStack> vantix$changes(Map<EquipmentSlot, ItemStack> before, Operation<Map<EquipmentSlot, ItemStack>> game) {
        boolean bare = vantix$nothing();
        if (bare && vantix$bareBefore) return null;
        boolean none = true;
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            ItemStack was = before.get(slot), is = getItemBySlot(slot);
            if (was == is && was != null) {
                none &= was.isEmpty();
                continue;
            }
            if (was != null && was.isEmpty() && is.isEmpty()) continue;
            none = false;
            if (was == null || !ItemStack.matches(is, was)) {
                vantix$bareBefore = false;
                return game.call(before);
            }
        }
        vantix$bareBefore = bare && none;
        return null;
    }
}
