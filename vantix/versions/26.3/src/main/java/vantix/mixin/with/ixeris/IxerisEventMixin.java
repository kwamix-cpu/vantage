package vantix.mixin.with.ixeris;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.lwjgl.sdl.SDL_Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Ixeris takes new memory each time it looks for input, thousands of times a second, and gives it back since there mostly is none. It holds on to it here. */
@Pseudo
@Mixin(targets = "me.decce.ixeris.core.sdl.SdlEventQueue", remap = false)
public abstract class IxerisEventMixin {
    @Unique private SDL_Event vantix$empty;

    @WrapOperation(method = "pollEvent", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDL_Event;malloc()Lorg/lwjgl/sdl/SDL_Event;"), require = 0, remap = false)
    private SDL_Event vantix$take(Operation<SDL_Event> make) {
        SDL_Event empty = vantix$empty;
        vantix$empty = null;
        return empty != null ? empty : make.call();
    }

    @WrapOperation(method = "pollEvent", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDL_Event;free()V"), require = 0, remap = false)
    private void vantix$keep(SDL_Event event, Operation<Void> free) {
        if (vantix$empty == null) vantix$empty = event;
        else free.call(event);
    }
}
