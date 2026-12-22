package vantage.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vantage.config.Prefs;

/** The shadow under the game's text: as it is, half as strong, or none. */
@Mixin(targets = "net.minecraft.client.gui.Font$PreparedTextBuilder")
public abstract class TextShadowMixin {
    @Inject(method = "getShadowColor", at = @At("RETURN"), cancellable = true, require = 0)
    private void vantage$shadow(CallbackInfoReturnable<Integer> cir) {
        int how = Prefs.Appearance.TEXT_SHADOW.i(), color = cir.getReturnValueI();
        if (how == 1) cir.setReturnValue((color >>> 25) << 24 | color & 0xFFFFFF);
        else if (how == 2) cir.setReturnValue(0);
    }
}
