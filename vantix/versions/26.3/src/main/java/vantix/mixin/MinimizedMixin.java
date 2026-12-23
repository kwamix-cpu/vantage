package vantix.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.WindowsWindow;

/** A minimized window on Windows has no picture, and some drivers wait or fail when they're given one. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
public abstract class MinimizedMixin {
    @Inject(method = "presentTexture", at = @At("HEAD"), cancellable = true)
    private void vantix$nowhere(CallbackInfo ci) { if (WindowsWindow.minimized()) ci.cancel(); }
}
