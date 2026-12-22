package vantix.mixin;

import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.still.Still;

/** Still blocks are drawn with the game's own solid entities. */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public abstract class StillDrawMixin {
    @Inject(method = "executeSolid", at = @At("RETURN"), require = 0)
    private void vantix$draw(CallbackInfo ci) { Still.draw(null); }
}
