package vantix.mixin.with.polytone;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Your own inventory isn't of any kind, and the game throws an error when asked for it. Polytone asks for every slot in every frame and catches the error each time. */
@Pseudo
@Mixin(targets = {"net.mehvahdjukaar.polytone.content.slotify.GuiModifierManager", "net.mehvahdjukaar.polytone.slotify.GuiModifierManager"}, remap = false)
public abstract class PolytoneMenuMixin {
    @WrapOperation(method = {"getSlotModifiers", "getScreenModifier"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;getType()Lnet/minecraft/world/inventory/MenuType;", remap = true), require = 0, remap = false)
    private MenuType<?> vantix$orNone(AbstractContainerMenu menu, Operation<MenuType<?>> ask) {
        return ((MenuTypeAccessor) menu).vantix$type() == null ? null : ask.call(menu);
    }
}
