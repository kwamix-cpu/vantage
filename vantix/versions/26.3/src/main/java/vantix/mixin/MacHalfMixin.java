package vantix.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.sdl.SDLVideo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

/** Asks macOS for a window that isn't in Retina's double size. */
@Mixin(Window.class)
public abstract class MacHalfMixin {
    @ModifyExpressionValue(method = "createWindow", at = @At(value = "CONSTANT", args = "longValue=8224"))
    private long vantix$half(long flags) {
        return Looks.Screen.MAC_HALF.on() && System.getProperty("os.name", "").startsWith("Mac") ? flags & ~SDLVideo.SDL_WINDOW_HIGH_PIXEL_DENSITY : flags;
    }
}
