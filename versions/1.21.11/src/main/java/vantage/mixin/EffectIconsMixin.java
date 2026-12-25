package vantage.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out the game's own effect icons while Vantage's Potion effects are on screen. */
@Mixin(Gui.class)
public abstract class EffectIconsMixin {
    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void vantage$effects(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (vantage.hud.Hud.EFFECTS.replacesIcons()) ci.cancel();
    }
}
