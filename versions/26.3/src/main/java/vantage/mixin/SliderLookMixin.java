package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** Sliders on the game's menus: name, value and a thin track. */
@Mixin(AbstractSliderButton.class)
public abstract class SliderLookMixin {
    @Shadow protected double value;

    @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$slider(GuiGraphicsExtractor g, int mx, int my, float delta, CallbackInfo ci) {
        if (GameScreens.slider(new Gfx(g), (AbstractSliderButton) (Object) this, value)) ci.cancel();
    }

    @ModifyArg(method = "setValueFromMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractSliderButton;setValue(D)V"), require = 0)
    private double vantage$alongTrack(double v) {
        return GameScreens.sliderValue((AbstractSliderButton) (Object) this, v);
    }
}
