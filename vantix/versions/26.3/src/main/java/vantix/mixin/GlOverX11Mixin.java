package vantix.mixin;

import com.mojang.renderpearl.backend.opengl.GlBackend;
import org.lwjgl.opengl.GL;
import org.lwjgl.sdl.SDLHints;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.Configuration;
import org.lwjgl.system.SharedLibrary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * On Linux the game's two libraries for OpenGL can each pick another way to it: one for Wayland and one for X11. The game
 * sees they don't match and has no OpenGL then. Here the first one is asked again for the way that the window took.
 */
@Mixin(GlBackend.class)
public abstract class GlOverX11Mixin {
    @Inject(method = "loadLibrary", at = @At("HEAD"))
    private void vantix$sameWay(CallbackInfo ci) {
        boolean x11 = "x11".equals(SDLVideo.SDL_GetCurrentVideoDriver()) && !SDLHints.SDL_GetHintBoolean(SDLHints.SDL_HINT_VIDEO_FORCE_EGL, false);
        if (!x11 || Configuration.OPENGL_CONTEXT_API.get() != null || !(GL.getFunctionProvider() instanceof SharedLibrary library) || !library.getName().contains("EGL")) return;
        for (String way : new String[]{"native", null}) {
            GL.destroy();
            Configuration.OPENGL_CONTEXT_API.set(way);
            try {
                GL.create();
                return;
            } catch (RuntimeException | LinkageError e) {
                if (way == null) throw e;
            }
        }
    }
}
