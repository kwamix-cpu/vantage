package vantix.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The inventory and drop keys also work in an inventory when they're on a mouse button. The game only looks at the keyboard there. */
@Mixin(AbstractContainerScreen.class)
public abstract class MouseKeysMixin {
    @Shadow protected Slot hoveredSlot;

    @Shadow protected abstract void slotClicked(Slot slot, int id, int button, ContainerInput how);

    @Inject(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;getHoveredSlot(DD)Lnet/minecraft/world/inventory/Slot;"), cancellable = true)
    private void vantix$button(MouseButtonEvent click, boolean twice, CallbackInfoReturnable<Boolean> cir) {
        var keys = Minecraft.getInstance().options;
        if (keys.keyInventory.matchesMouse(click)) {
            ((AbstractContainerScreen<?>) (Object) this).onClose();
            cir.setReturnValue(true);
        } else if (hoveredSlot != null && hoveredSlot.hasItem() && keys.keyDrop.matchesMouse(click)) {
            slotClicked(hoveredSlot, hoveredSlot.index, click.hasControlDown() ? 1 : 0, ContainerInput.THROW);
            cir.setReturnValue(false);
        }
    }
}
