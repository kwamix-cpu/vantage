package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.tweaks.SlotLocks;

/** Locked inventory slots: clicks on them stop here, and they get their mark. */
@Mixin(AbstractContainerScreen.class)
public abstract class SlotLockMixin {
    @Shadow @Final protected AbstractContainerMenu menu;

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$click(Slot slot, int id, int button, ContainerInput type, CallbackInfo ci) {
        if (SlotLocks.click(slot, button, type.name(), menu.slots)) ci.cancel();
    }

    @Inject(method = "extractSlot", at = @At("TAIL"), require = 0)
    private void vantage$mark(GuiGraphicsExtractor g, Slot slot, int mx, int my, CallbackInfo ci) { SlotLocks.draw(new Gfx(g), slot); }
}
