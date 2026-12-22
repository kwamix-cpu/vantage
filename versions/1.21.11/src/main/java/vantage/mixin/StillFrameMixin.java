package vantage.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantage.vantix.Still;

/** Still blocks get ready where the game gets its block entities ready. */
@Mixin(LevelRenderer.class)
public abstract class StillFrameMixin {
    @Inject(method = "submitBlockEntities", at = @At("RETURN"), require = 0)
    private void vantage$prepare(CallbackInfo ci) { Still.prepare(); }
}
