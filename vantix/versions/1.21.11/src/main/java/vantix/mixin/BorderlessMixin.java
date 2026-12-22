package vantix.mixin;

import com.mojang.blaze3d.platform.Monitor;
import com.mojang.blaze3d.platform.ScreenManager;
import com.mojang.blaze3d.platform.VideoMode;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vantix.compat.GameWindow;

/** Borderless fullscreen: a window without a frame over the whole monitor, in place of taking the monitor over. */
@Mixin(Window.class)
public abstract class BorderlessMixin implements GameWindow.Again {
    @Shadow @Final private long handle;
    @Shadow @Final private ScreenManager screenManager;
    @Shadow private boolean fullscreen;
    @Shadow private boolean dirty;
    @Shadow private int x;
    @Shadow private int y;
    @Shadow private int width;
    @Shadow private int height;
    @Shadow private int windowedX;
    @Shadow private int windowedY;
    @Shadow private int windowedWidth;
    @Shadow private int windowedHeight;
    @Unique private boolean vantix$borderless;

    @Shadow public abstract void changeFullscreenVideoMode();

    @Override
    public void vantix$again() {
        dirty = true;
        changeFullscreenVideoMode();
    }

    @Inject(method = "setMode", at = @At("HEAD"), cancellable = true)
    private void vantix$setMode(CallbackInfo ci) {
        if (!fullscreen || !GameWindow.makes()) {
            if (vantix$borderless) {
                vantix$borderless = false;
                GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
                // the game remembers where the window is now as where it was before fullscreen
                x = windowedX;
                y = windowedY;
                width = windowedWidth;
                height = windowedHeight;
            }
            return;
        }
        Monitor monitor = screenManager.findBestMonitor((Window) (Object) this);
        if (monitor == null) return;
        if (!vantix$borderless && GLFW.glfwGetWindowMonitor(handle) == 0) {
            windowedX = x;
            windowedY = y;
            windowedWidth = width;
            windowedHeight = height;
        }
        VideoMode mode = monitor.getCurrentMode();
        x = monitor.getX();
        y = monitor.getY();
        width = mode.getWidth();
        // Windows and some drivers turn a window of exactly the monitor's size into exclusive fullscreen: one row more keeps it a window
        height = mode.getHeight() + (GameWindow.WINDOWS ? 1 : 0);
        GLFW.glfwSetWindowAttrib(handle, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwSetWindowMonitor(handle, 0, x, y, width, height, GLFW.GLFW_DONT_CARE);
        vantix$borderless = true;
        ci.cancel();
    }
}
