package vantix.mixin;

import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.ScreenArea;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantix.compat.Placed;

import java.util.List;

@Mixin(GuiRenderState.class)
public abstract class MenuStateMixin {
    @Inject(method = "hasIntersection", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantix$under(ScreenRectangle place, List<? extends ScreenArea> what, CallbackInfoReturnable<Boolean> ci) {
        if (what instanceof Placed<?> p && p.known()) ci.setReturnValue(p.under(place));
    }
}
