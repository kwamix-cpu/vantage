package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** The buttons of In-Game Account Switcher's pop-ups in Vantage's look; what they do stays its own. */
@Pseudo
@Mixin(targets = "ru.vidtu.ias.screen.PopupButton")
public abstract class AccountButtonMixin {
    @Shadow(remap = false) private float red;
    @Shadow(remap = false) private float green;

    @Inject(method = "extractContents", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$box(GuiGraphicsExtractor g, int mx, int my, float delta, CallbackInfo ci) {
        if (GameScreens.popupButton(new Gfx(g), (AbstractButton) (Object) this, red, green)) ci.cancel();
    }
}
