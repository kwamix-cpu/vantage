package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** Buttons on the game menu and the server list get Vantage's box; the label and icon stay the game's. */
@Mixin(AbstractButton.class)
public abstract class ButtonLookMixin {
    @Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$box(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (GameScreens.button(new Gfx(g), (AbstractButton) (Object) this)) ci.cancel();
    }
}
