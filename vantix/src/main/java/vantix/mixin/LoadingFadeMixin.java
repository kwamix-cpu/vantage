package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.Mc;

/** The loading screen goes away as soon as everything is loaded, without waiting or fading. */
@Mixin(LoadingOverlay.class)
public abstract class LoadingFadeMixin {
    @Shadow private long fadeOutStart;

    @ModifyReturnValue(method = "isReadyToFadeOut", at = @At("RETURN"))
    private boolean vantix$ready(boolean ready) { return true; }

    @Inject(method = "tick", at = @At("TAIL"))
    private void vantix$gone(CallbackInfo ci) {
        if (fadeOutStart > -1L) Mc.endLoading((LoadingOverlay) (Object) this);
    }
}
