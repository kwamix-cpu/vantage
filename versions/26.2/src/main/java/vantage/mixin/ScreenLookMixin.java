package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** Vantage's panel behind the game menu and the server list. */
@Mixin({Screen.class, PauseScreen.class})
public abstract class ScreenLookMixin {
    @Inject(method = "extractBackground", at = @At("TAIL"), require = 0)
    private void vantage$panel(GuiGraphicsExtractor g, int mx, int my, float delta, CallbackInfo ci) {
        GameScreens.background(new Gfx(g), (Screen) (Object) this);
    }
}
