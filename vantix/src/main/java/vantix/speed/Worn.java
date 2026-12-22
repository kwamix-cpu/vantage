package vantix.speed;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.Map;

/** Whether a mob never had anything in its hands or on its body. */
public interface Worn {
    boolean vantix$nothing();

    /** For a mob: whether it wears the same as before. */
    default boolean vantix$same(Map<EquipmentSlot, ItemStack> before) { return false; }
}
