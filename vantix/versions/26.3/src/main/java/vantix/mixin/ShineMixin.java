package vantix.mixin;

import net.minecraft.client.gui.render.GuiItemAtlas;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GuiItemRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Shine;
import vantix.hud.MovingItems;

/** See {@link Shine}. It goes where the game puts letters, which are drawn after all pictures that they lie on. */
@Mixin(GuiRenderer.class)
public abstract class ShineMixin {
    @Shadow @Final private GuiRenderState renderState;

    @Inject(method = "prepareItemElements", at = @At("HEAD"))
    private void vantix$frame(CallbackInfo ci) {
        MovingItems.frame();
        Shine.frame();
    }

    @Inject(method = "submitBlitFromItemAtlas", at = @At("TAIL"))
    private void vantix$shine(GuiItemRenderState item, GuiItemAtlas.SlotView view, CallbackInfo ci) {
        int all = view.textureView().getWidth(0), left = Math.round(view.u0() * all), size = Math.round(view.u1() * all) - left, top = Math.round(view.v0() * all);
        float[] uv = MovingItems.shine(item.itemStackRenderState(), left / size, (all - top) / size);
        if (uv != null) renderState.addGlyphToCurrentLayer(new Shine(item, view.textureView(), uv, left, top, size));
    }
}
