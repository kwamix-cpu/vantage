package vantix.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.States;

/** See {@link States}. */
@Mixin(LevelRenderer.class)
public abstract class EntityRoundMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void vantix$start(CallbackInfo ci) { States.round(true); }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"))
    private void vantix$end(CallbackInfo ci) { States.round(false); }
}
