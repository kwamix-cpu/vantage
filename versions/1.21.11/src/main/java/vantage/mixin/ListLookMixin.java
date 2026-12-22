package vantage.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.layouts.LayoutElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.compat.Gfx;
import vantage.ui.GameScreens;

/** Lists on screens with the Vantage look: rows you pick become cards, without the game's list background, lines and white box. */
@Mixin(AbstractSelectionList.class)
public abstract class ListLookMixin {
    @Inject(method = {"renderListBackground", "renderListSeparators"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noFrame(GuiGraphics g, CallbackInfo ci) {
        if (GameScreens.plainList()) ci.cancel();
    }

    @Inject(method = "renderSelection", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$noBox(CallbackInfo ci) {
        if (GameScreens.plainList() && GameScreens.cards(this)) ci.cancel();
    }

    @Inject(method = "renderItem", at = @At("HEAD"), require = 0)
    private void vantage$card(GuiGraphics g, int mx, int my, float delta, @Coerce LayoutElement e, CallbackInfo ci) {
        if (!GameScreens.cards(this) || !GameScreens.plainList()) return;
        boolean over = mx >= e.getX() && mx < e.getX() + e.getWidth() && my >= e.getY() && my < e.getY() + e.getHeight();
        GameScreens.row(new Gfx(g), e.getX(), e.getY(), e.getWidth(), e.getHeight(), ((AbstractSelectionList<?>) (Object) this).getSelected() == e, over);
    }
}
