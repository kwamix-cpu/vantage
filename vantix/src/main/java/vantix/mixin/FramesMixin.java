package vantix.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Frames;

/** See {@link Frames}. The game does this after every picture, also without a world. */
@Mixin(LevelRenderer.class)
public abstract class FramesMixin {
    @Inject(method = "endFrame", at = @At("HEAD"))
    private void vantix$next(CallbackInfo ci) { Frames.next(); }
}
