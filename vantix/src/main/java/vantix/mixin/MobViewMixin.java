package vantix.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.config.Looks;

@Mixin(GameRenderer.class)
public abstract class MobViewMixin {
    @Inject(method = {"setPostEffect", "setSpectatedEntityPostEffect"}, at = @At("HEAD"), cancellable = true)
    private void vantix$plain(CallbackInfo ci) { if (Looks.Screen.NO_EFFECTS.on()) ci.cancel(); }
}
