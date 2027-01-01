package vantage.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.Scenes;

/** Your own main menu background behind the screens you open from there too, and nothing blurred behind the server list. */
@Mixin(Screen.class)
public abstract class OwnBackgroundMixin {
    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$own(GuiGraphics g, float delta, CallbackInfo ci) {
        Screen s = (Screen) (Object) this;
        if (Scenes.own(new Gfx(g), s.width, s.height)) ci.cancel();
    }

    @Inject(method = "renderBlurredBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$sharp(GuiGraphics g, CallbackInfo ci) {
        if (Scenes.sharpBehind((Screen) (Object) this)) ci.cancel();
    }
}
