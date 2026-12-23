package vantix.mixin.with.gnetum;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gnetum empties the depth of its picture of the HUD to what's nearest in this version, not farthest, so your hand never showed in it. */
@Pseudo
@Mixin(targets = "me.decce.gnetum.Framebuffers", remap = false)
public abstract class GnetumDepthMixin {
    @Shadow public abstract void resize();

    @ModifyExpressionValue(method = "clear", at = @At(value = "CONSTANT", args = "doubleValue=1.0"), require = 0, remap = false)
    private double vantix$farthest(double nearest) { return 0; }

    /** It only follows the size of the window once the HUD is drawn, which is after the hand. */
    @Inject(method = "bind", at = @At("HEAD"), require = 0, remap = false)
    private void vantix$size(CallbackInfo ci) { resize(); }
}
