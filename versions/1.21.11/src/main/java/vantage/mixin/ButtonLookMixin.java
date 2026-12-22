package vantage.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** Buttons on the game's menus get Vantage's box, and settings a switch or a chip; other labels and icons stay the game's. */
@Mixin(AbstractButton.class)
public abstract class ButtonLookMixin {
    @Inject(method = "renderDefaultSprite", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$box(GuiGraphics g, CallbackInfo ci) {
        if (GameScreens.button(new Gfx(g), (AbstractButton) (Object) this)) ci.cancel();
    }

    @Inject(method = "renderDefaultLabel", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$label(CallbackInfo ci) {
        if (GameScreens.skipLabel(this)) ci.cancel();
    }
}
