package vantix.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.SDLEventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.sdl.SDL_Event;
import org.lwjgl.sdl.SDL_MouseMotionEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * What the mouse and the keys did is handled a bit later, but where it's read from holds the next event by then: some
 * mouse movements counted twice and others not at all. So it's read right away.
 */
@Mixin(SDLEventHandler.class)
public abstract class EventCopyMixin {
    @Shadow private static long getWindowHandle(SDL_Event event) { throw new AssertionError(); }

    @WrapOperation(method = "handleMouseMotionEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"))
    private void vantix$moved(Minecraft mc, Runnable late, Operation<Void> run, @Local SDL_MouseMotionEvent event, @Local long window) {
        double x = event.x(), y = event.y(), dx = event.xrel(), dy = event.yrel();
        run.call(mc, (Runnable) () -> mc.mouseHandler.onMove(window, x, y, dx, dy));
    }

    @WrapOperation(method = "handleKeyEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;execute(Ljava/lang/Runnable;)V"))
    private void vantix$pressed(Minecraft mc, Runnable late, Operation<Void> run, SDL_Event event, @Local int action, @Local KeyEvent key) {
        long window = getWindowHandle(event);
        run.call(mc, (Runnable) () -> mc.keyboardHandler.keyPress(window, action, key));
    }
}
