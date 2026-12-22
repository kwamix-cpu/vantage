package vantage.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** The server list's rows as Vantage cards, without the game's list background, lines and white selection box. */
@Mixin(AbstractSelectionList.class)
public abstract class ServerRowMixin {
    private boolean vantage$styled() { return (Object) this instanceof ServerSelectionList && GameScreens.plainList(); }

    @Inject(method = {"extractListBackground", "extractListSeparators"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noFrame(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (vantage$styled()) ci.cancel();
    }

    @Inject(method = "extractSelection", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noBox(CallbackInfo ci) {
        if (vantage$styled()) ci.cancel();
    }

    @Inject(method = "extractItem", at = @At("HEAD"), require = 0)
    private void vantage$card(GuiGraphicsExtractor g, int mx, int my, float delta, @Coerce LayoutElement e, CallbackInfo ci) {
        if (!vantage$styled() || !(e instanceof ServerSelectionList.OnlineServerEntry || e instanceof ServerSelectionList.NetworkServerEntry)) return;
        boolean over = mx >= e.getX() && mx < e.getX() + e.getWidth() && my >= e.getY() && my < e.getY() + e.getHeight();
        GameScreens.row(new Gfx(g), e.getX(), e.getY(), e.getWidth(), e.getHeight(), ((ServerSelectionList) (Object) this).getSelected() == e, over);
    }
}
