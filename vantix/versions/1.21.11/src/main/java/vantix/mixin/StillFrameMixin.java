package vantix.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.still.Still;

/** Still blocks get ready where the game gets its block entities ready. */
@Mixin(LevelRenderer.class)
public abstract class StillFrameMixin {
    @Inject(method = "submitBlockEntities", at = @At("RETURN"), require = 0)
    private void vantix$prepare(CallbackInfo ci) { Still.prepare(); }
}
