package vantix.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.draw.OneFence;
import vantix.draw.Stream;

/** See {@link Stream} and {@link OneFence}. */
@Mixin(RenderSystem.class)
public abstract class StreamEndMixin {
    @Inject(method = "flipFrame", at = @At("HEAD"))
    private static void vantix$next(CallbackInfo ci) { Stream.next(); }

    @Inject(method = "flipFrame", at = @At("RETURN"))
    private static void vantix$fence(CallbackInfo ci) { OneFence.set(); }
}
