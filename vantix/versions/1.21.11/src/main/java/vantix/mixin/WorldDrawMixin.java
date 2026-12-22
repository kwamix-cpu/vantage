package vantix.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.item.Flat;

/** Tells {@link Flat} when the world is being drawn. */
@Mixin(LevelRenderer.class)
public abstract class WorldDrawMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void vantix$start(CallbackInfo ci) { Flat.world(true); }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void vantix$end(CallbackInfo ci) { Flat.world(false); }
}
