package vantage.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.vantix.Still;

/** Still blocks are drawn with the game's own solid entities. */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public abstract class StillDrawMixin {
    @Inject(method = "executeSolid", at = @At("RETURN"), require = 0)
    private void vantage$draw(RenderPass pass, CallbackInfo ci) { Still.draw(pass); }
}
