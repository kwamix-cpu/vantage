package vantix.mixin;

import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.ChartBars;

/** Bars wait in {@link ChartBars}, and go in before anything else does. */
@Mixin(GuiRenderState.class)
public abstract class ChartScreenMixin {
    @Inject(method = "addGuiElement", at = @At("HEAD"), cancellable = true)
    private void vantix$bar(GuiElementRenderState one, CallbackInfo ci) {
        if (ChartBars.takes((GuiRenderState) (Object) this, one)) ci.cancel();
    }

    @Inject(method = {"addText", "addItem", "addPicturesInPictureState", "addBlitToCurrentLayer", "addGlyphToCurrentLayer", "nextStratum", "blurBeforeThisStratum", "up", "reset"}, at = @At("HEAD"))
    private void vantix$first(CallbackInfo ci) { ChartBars.send((GuiRenderState) (Object) this); }
}
