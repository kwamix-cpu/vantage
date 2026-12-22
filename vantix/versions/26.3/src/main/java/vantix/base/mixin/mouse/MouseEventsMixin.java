package vantix.base.mixin.mouse;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.SDLEventHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLEvents;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_MouseMotionEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds up mouse movements that come right after each other. A fast mouse moves up to 8000 times a second, and each of
 * those otherwise goes through the game one at a time.
 */
@Mixin(SDLEventHandler.class)
abstract class MouseEventsMixin {
    @Shadow @Final private Minecraft minecraft;

    @Unique private boolean vantix$moved;
    @Unique private long vantix$window;
    @Unique private double vantix$x, vantix$y, vantix$byX, vantix$byY;

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDL_Event;type()I", remap = false))
    private int vantix$next(SDL_Event event, Operation<Integer> type) {
        int kind = type.call(event);
        if (kind != SDLEvents.SDL_EVENT_MOUSE_MOTION) vantix$move();
        return kind;
    }

    @WrapOperation(method = "pollEvents", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/SDLEventHandler;handleMouseMotionEvent(Lorg/lwjgl/sdl/SDL_Event;)V"))
    private void vantix$add(SDLEventHandler handler, SDL_Event event, Operation<Void> move) {
        long window = SDLEvents.SDL_GetWindowFromEvent(event);
        if (vantix$moved && window != vantix$window) vantix$move();
        SDL_MouseMotionEvent by = event.motion();
        vantix$moved = true;
        vantix$window = window;
        vantix$x = by.x();
        vantix$y = by.y();
        vantix$byX += by.xrel();
        vantix$byY += by.yrel();
    }

    @Inject(method = "pollEvents", at = @At("RETURN"))
    private void vantix$last(CallbackInfo ci) {
        vantix$move();
    }

    @Unique
    private void vantix$move() {
        if (!vantix$moved) return;
        vantix$moved = false;
        double byX = vantix$byX, byY = vantix$byY;
        vantix$byX = vantix$byY = 0;
        minecraft.mouseHandler.onMove(vantix$window, vantix$x, vantix$y, byX, byY);
    }
}
