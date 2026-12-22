package vantage.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.ui.Skin;

/** The chat's and player list's black boxes in the menu's colour while the Vantage look is on for the HUD. */
@Mixin({ChatComponent.class, PlayerTabOverlay.class})
public abstract class TintMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
    private void vantage$on(CallbackInfo ci) { Skin.tint(true); }

    @Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
    private void vantage$off(CallbackInfo ci) { Skin.tint(false); }
}
