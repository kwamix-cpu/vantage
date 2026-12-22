package vantix.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;
import vantix.config.Prefs;

/** Which kind of fullscreen the game uses. This version only has exclusive, so Vantix makes the borderless window. */
public final class GameWindow {
    public static final boolean WINDOWS = Util.getPlatform() == Util.OS.WINDOWS;

    private GameWindow() {}

    /** The window, asked to go fullscreen again after its kind changed. */
    public interface Again {
        void vantix$again();
    }

    public static boolean borderless() { return Prefs.Video.BORDERLESS.on(); }

    public static void borderless(boolean on) {
        if (borderless() == on) return;
        Prefs.Video.BORDERLESS.set(on);
        again();
    }

    /** Whether Vantix makes the fullscreen window. */
    public static boolean makes() { return borderless() && can() && !vantix.perf.Fullscreen.HANDLED_ELSEWHERE; }

    /** The kind picked always counts straight away here. */
    public static boolean needsRestart() { return false; }

    private static void again() {
        var window = Minecraft.getInstance().getWindow();
        if (window != null && window.isFullscreen()) ((Again) (Object) window).vantix$again();
    }

    /** On macOS and Wayland a window can't cover the screen by itself, and the game's own fullscreen is as good as borderless there. */
    private static boolean can() {
        int platform = GLFW.glfwGetPlatform();
        return platform == GLFW.GLFW_PLATFORM_WIN32 || platform == GLFW.GLFW_PLATFORM_X11;
    }
}
