package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.speed.Worn;

/** Dragon heads make a mob larger, so the game looks at every mob's head to know if it's on screen. A mob that wears nothing has none. */
@Mixin(LivingEntityRenderer.class)
public abstract class BareHeadMixin {
    @WrapOperation(method = "getBoundingBoxForCulling", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack vantix$head(LivingEntity mob, EquipmentSlot slot, Operation<ItemStack> look) {
        // with Lithium there, the part that knows it is left out
        return mob instanceof Worn worn && worn.vantix$nothing() ? ItemStack.EMPTY : look.call(mob, slot);
    }
}
