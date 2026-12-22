package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import vantix.config.Looks;

/** A swap interval of -1 is VSync that lets a late frame through; drivers without it say no and get the usual one. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlSurface")
public abstract class AdaptiveSyncMixin {
    @WrapOperation(method = "configure", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_GL_SetSwapInterval(I)Z"))
    private boolean vantix$late(int interval, Operation<Boolean> set) {
        return interval == 1 && Looks.Screen.ADAPTIVE.on() && set.call(-1) || set.call(interval);
    }
}
