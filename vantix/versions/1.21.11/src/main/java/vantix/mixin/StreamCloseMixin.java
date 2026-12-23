package vantix.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.Stream;

/** See {@link Stream}. */
@Mixin(GameRenderer.class)
public abstract class StreamCloseMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void vantix$close(CallbackInfo ci) { Stream.close(); }
}
