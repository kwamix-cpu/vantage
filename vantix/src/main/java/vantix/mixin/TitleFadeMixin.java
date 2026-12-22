package vantix.mixin;

import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The title screen is there at once. */
@Mixin(TitleScreen.class)
public abstract class TitleFadeMixin {
    @Shadow private boolean fading;

    @Inject(method = "<init>(ZLnet/minecraft/client/gui/components/LogoRenderer;)V", at = @At("TAIL"))
    private void vantix$now(CallbackInfo ci) { fading = false; }
}
